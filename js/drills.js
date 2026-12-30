/* Drill library: data + page + detail modal with animation player */

/* Helper to build an entity quickly */
const P = (num, team, path, times) => ({ id: "p" + num + team + Math.random().toString(36).slice(2, 5), type: "player", num, team, path, times });
const B = (path, times) => ({ id: "ball" + Math.random().toString(36).slice(2, 6), type: "ball", path, times });
const C = (x, y) => ({ type: "cone", path: [[x, y]] });

const DRILLS = [
  {
    id: "rondo", name: "Rondo 4v1", cat: "Possession", level: "beg", dur: 12, players: 5,
    why: "Fast decisions under pressure — the heart of modern possession play.",
    points: ["Body open, receive on the back foot", "Two-touch rhythm: scan before the ball arrives", "Pressing player: curve your run to cut the easier pass"],
    anim: { duration: 4, entities: [
      C(38, 26), C(58, 26), C(38, 40), C(58, 40),
      P(1, "us", [[42, 24], [42, 24], [54, 24]]), P(2, "us", [[62, 30], [62, 30], [62, 38]]),
      P(3, "us", [[54, 42], [42, 42], [42, 42]]), P(4, "us", [[36, 34], [46, 34], [46, 34]]),
      P(9, "them", [[50, 32], [49, 33], [50, 32]]),
      B([[42, 24], [62, 30], [42, 42], [46, 34], [54, 24]]),
    ] },
  },
  {
    id: "wallpass", name: "Wall Pass / Give & Go", cat: "Passing", level: "beg", dur: 10, players: 3,
    why: "The simplest way to beat a defender: pass and run past them.",
    points: ["Passer: play firm, to the safe side", "Runner: accelerate the moment you release it", "Timing: arrive as the ball does, not before"],
    anim: { duration: 3, entities: [
      C(30, 45), C(30, 30), C(46, 45), C(46, 30),
      P(7, "us", [[34, 50], [30, 36], [30, 36]]), P(8, "us", [[30, 32], [38, 28], [38, 28]]),
      P(4, "them", [[41, 40], [40, 41], [41, 40]]),
      B([[34, 50], [36, 31], [33, 33]]),
    ] },
  },
  {
    id: "overlap", name: "Overlapping Run", cat: "Attacking", level: "int", dur: 12, players: 4,
    why: "Create a 2v1 on the wing and stretch the opposition block.",
    points: ["Winger holds the ball to freeze the defender", "Full-back scans and attacks the outside shoulder", "Winger's pass: shaped around the defender"],
    anim: { duration: 4, entities: [
      C(14, 20), C(30, 18), C(14, 34),
      P(7, "us", [[20, 30], [26, 26], [34, 24], [42, 20]]), P(2, "us", [[12, 42], [12, 40], [20, 36], [30, 30]]),
      P(5, "them", [[26, 34], [27, 33], [28, 31], [29, 29]]),
      B([[20, 30], [24, 27], [26, 27], [40, 22]]),
    ] },
  },
  {
    id: "thirdman", name: "Third-Man Run", cat: "Attacking", level: "adv", dur: 14, players: 4,
    why: "Bypass the pressing line before it can react — a Pep Guardiola staple.",
    points: ["First pass must be secure and draw pressure", "The runner starts before the first pass is made", "Second pass: into space, not at feet"],
    anim: { duration: 4.2, entities: [
      P(6, "us", [[30, 45], [30, 45], [42, 40], [42, 40]]), P(8, "us", [[44, 34], [47, 31], [50, 28], [50, 28]]),
      P(9, "us", [[34, 28], [48, 22], [58, 20], [58, 20]]),
      P(4, "them", [[40, 38], [42, 35], [44, 32], [44, 32]]), P(5, "them", [[36, 24], [44, 21], [52, 19], [52, 19]]),
      B([[30, 45], [46, 30], [56, 21]]),
    ] },
  },
  {
    id: "press", name: "Pressing Triggers", cat: "Defending", level: "int", dur: 12, players: 5,
    why: "Press together, win the ball together — the trigger decides it.",
    points: ["Trigger: bad touch, back to goal, or a loose pass", "Nearest man sprints to show one way", "Others: mark passing lanes, not players"],
    anim: { duration: 4, entities: [
      P(10, "them", [[55, 30], [51, 31], [49, 32]]), P(8, "them", [[60, 38], [58, 38], [57, 38]]),
      P(4, "us", [[42, 34], [47, 33], [50, 33]]), P(6, "us", [[48, 24], [50, 26], [52, 27]]),
      P(2, "us", [[36, 40], [38, 40], [40, 40]]),
      B([[55, 30], [53, 31], [51, 32]]),
    ] },
  },
  {
    id: "linebreak", name: "Breaking the Lines", cat: "Possession", level: "adv", dur: 14, players: 6,
    why: "Vertical passes through midfield are the most valuable in the game.",
    points: ["Midfielder: receive between the lines, on the half-turn", "Movement must come before the pass", "If no line-break: recycle and switch"],
    anim: { duration: 4.4, entities: [
      P(4, "us", [[20, 45], [20, 45], [20, 45]]), P(8, "us", [[34, 36], [40, 34], [40, 34]]),
      P(10, "us", [[36, 22], [44, 22], [44, 22]]), P(9, "us", [[52, 30], [58, 28], [58, 28]]),
      P(6, "them", [[38, 30], [42, 30], [42, 30]]), P(5, "them", [[38, 27], [41, 27], [41, 27]]),
      B([[20, 45], [40, 34], [57, 28]]),
    ] },
  },
  {
    id: "1v1box", name: "1v1 to Goal", cat: "Finishing", level: "beg", dur: 12, players: 3,
    why: "Finishing under pressure decides games at every level.",
    points: ["Attack the space at speed — first touch past the defender", "Head up before the box: pick a corner early", "Defender: delay, don't dive in"],
    anim: { duration: 3.6, entities: [
      P(9, "us", [[36, 40], [30, 34], [18, 32]]), P(4, "them", [[34, 36], [28, 34], [20, 35]]),
      P(1, "them", [[8, 32], [8, 32], [8, 32]]),
      B([[38, 41], [26, 34], [10, 30]]),
    ] },
  },
  {
    id: "switch", name: "Switch of Play", cat: "Passing", level: "int", dur: 12, players: 5,
    why: "Move the press, exploit the fresh side of the pitch.",
    points: ["Draw the press to one side before switching", "Switch pass: flat and fast across the grass", "Far side: 2-3 players pre-positioned to attack"],
    anim: { duration: 4.2, entities: [
      P(6, "us", [[40, 44], [36, 44], [36, 44]]), P(8, "us", [[42, 36], [40, 36], [40, 36]]),
      P(11, "us", [[30, 20], [30, 20], [30, 20]]), P(2, "us", [[70, 46], [66, 44], [66, 44]]),
      P(7, "us", [[66, 24], [66, 24], [66, 24]]),
      B([[40, 44], [38, 36], [34, 22], [66, 24]]),
    ] },
  },
  {
    id: "boxshape", name: "Box Midfield Shape", cat: "Defending", level: "int", dur: 12, players: 5,
    why: "Compact distances make teams almost impossible to play through.",
    points: ["Never more than 10m between pressing partners", "Shift as a unit — the ball side moves first", "Balance: one player always covers the switch"],
    anim: { duration: 4, entities: [
      P(4, "us", [[30, 30], [26, 28], [26, 28]]), P(6, "us", [[30, 40], [26, 40], [26, 40]]),
      P(8, "us", [[38, 28], [34, 28], [34, 28]]), P(10, "us", [[38, 40], [34, 40], [34, 40]]),
      P(9, "them", [[50, 34], [46, 34], [46, 34]]),
      B([[50, 34], [48, 34], [46, 34]]),
    ] },
  },
  {
    id: "counter", name: "Counter-Attack Pattern", cat: "Attacking", level: "adv", dur: 14, players: 6,
    why: "Turn defence into a chance in under 10 seconds.",
    points: ["First pass forward, always", "Three runners: near post, far post, edge of box", "Support trails for the reset, not the sprint"],
    anim: { duration: 4.6, entities: [
      P(4, "us", [[20, 50], [20, 50], [20, 50]]), P(9, "us", [[35, 42], [48, 34], [62, 30]]),
      P(7, "us", [[30, 28], [46, 22], [64, 20]]), P(11, "us", [[28, 48], [46, 42], [66, 40]]),
      P(8, "us", [[22, 40], [26, 36], [26, 36]]),
      B([[24, 48], [50, 36], [62, 30], [64, 22]]),
    ] },
  },
  {
    id: "buildup", name: "Build-Up from the Back", cat: "Possession", level: "int", dur: 14, players: 6,
    why: "Patient, brave build-up is how all possession teams start attacks.",
    points: ["GK + CBs create a 3v2 against the press", "Pivot drops between the centre-backs", "Full-backs push high to stretch the pitch"],
    anim: { duration: 4.6, entities: [
      P(1, "us", [[8, 32], [8, 32], [8, 32]]), P(4, "us", [[16, 24], [16, 24], [16, 24]]),
      P(5, "us", [[16, 40], [16, 40], [16, 40]]), P(6, "us", [[26, 32], [22, 32], [22, 32]]),
      P(2, "us", [[30, 16], [34, 14], [34, 14]]), P(3, "us", [[30, 48], [34, 50], [34, 50]]),
      P(9, "them", [[30, 28], [28, 28], [28, 28]]), P(10, "them", [[30, 36], [28, 36], [28, 36]]),
      B([[8, 32], [22, 32], [16, 24], [34, 14]]),
    ] },
  },
  {
    id: "finbox", name: "Finishing Circuit", cat: "Finishing", level: "beg", dur: 12, players: 4,
    why: "Repetition with real timing — every rep ends in a shot.",
    points: ["One touch to set, one to finish", "Shoot across the keeper when in doubt", "Follow every shot in for rebounds"],
    anim: { duration: 3.6, entities: [
      C(30, 20), C(30, 44),
      P(9, "us", [[32, 32], [20, 30], [20, 30]]), P(10, "us", [[36, 44], [24, 40], [24, 40]]),
      P(1, "them", [[8, 32], [8, 32], [8, 32]]),
      B([[36, 44], [22, 38], [10, 28]]),
    ] },
  },
  {
    id: "seeger-5v3", name: "5v3 on Mini Goals", cat: "Passing", level: "int", dur: 12, players: 8,
    source: "Seeger — Spielnahes Fußballtraining (1.1.1)",
    why: "The overload provokes patient passing; mini goals demand precise finishing; the out team counters instantly.",
    points: ["Overload team: minimum 3 passes before shooting", "Out team: win it, strike immediately", "Buffer zones around the pitch force long, pressure-breaking passes", "Variants: contact limits, every 2nd pass direct, goals only count after 4-5 passes"],
    anim: { duration: 4.4, entities: [
      C(30, 12), C(52, 12), C(30, 52), C(52, 52),
      P(1, "us", [[28, 32], [28, 32], [28, 32]]), P(2, "us", [[42, 18], [42, 18], [42, 18]]),
      P(3, "us", [[46, 32], [46, 32], [46, 32]]), P(4, "us", [[42, 46], [42, 46], [42, 46]]),
      P(5, "us", [[64, 26], [64, 26], [64, 26]]),
      P(6, "them", [[54, 24], [50, 27], [48, 29]]), P(7, "them", [[54, 40], [50, 37], [48, 35]]),
      P(8, "them", [[58, 32], [54, 32], [52, 32]]),
      B([[28, 32], [46, 32], [42, 18], [64, 26]]),
    ] },
  },
  {
    id: "seeger-4v4plus4", name: "4v4+4 Depth Play", cat: "Attacking", level: "adv", dur: 12, players: 12,
    source: "Seeger — Spielnahes Fußballtraining (1.1.2, PDF pp. 16-17)",
    why: "Outside players force wall passes, third-man play and a pass into depth before any shot.",
    points: ["Coaching cue (authored, not from Seeger): use the free ball-side outsiders", "Goal only counts after involving an outsider (wall pass or third man)", "Finish directly, first time; no player may enter the yellow zones", "Variant: double points with the weak foot"],
    anim: { duration: 4.6, entities: [
      C(28, 20), C(28, 44), C(72, 20), C(72, 44),
      P(4, "us", [[36, 32], [36, 32], [36, 32]]), P(6, "us", [[46, 24], [46, 24], [46, 24]]),
      P(8, "us", [[46, 40], [46, 40], [46, 40]]), P(10, "us", [[56, 32], [56, 32], [56, 32]]),
      P(2, "us", [[20, 32], [24, 30], [26, 29]]),
      P(5, "them", [[42, 36], [42, 36], [42, 36]]), P(7, "them", [[52, 28], [52, 28], [52, 28]]),
      B([[36, 32], [22, 31], [30, 26], [56, 32]]),
    ] },
  },
  {
    id: "seeger-presszones", name: "Pressing Zones 6v6", cat: "Defending", level: "int", dur: 14, players: 12,
    source: "Seeger — Spielnahes Fußballtraining (1.5.3)",
    why: "A points system that rewards winning the ball high turns pressing into the game's own incentive.",
    points: ["Win the ball high + score = 3 points · win deep + score = 2", "Press as a connected line: jump together, cover shadows", "On winning: immediate switch to attack", "Marked zones make the reward visible"],
    anim: { duration: 4.6, entities: [
      P(4, "us", [[30, 20], [30, 20], [30, 20]]), P(5, "us", [[28, 32], [28, 32], [28, 32]]),
      P(3, "us", [[30, 44], [30, 44], [30, 44]]), P(6, "us", [[38, 26], [40, 28], [42, 30]]),
      P(9, "us", [[38, 38], [40, 36], [42, 34]]),
      P(2, "them", [[44, 24], [46, 25], [48, 26]]), P(8, "them", [[50, 32], [48, 32], [46, 32]]),
      P(10, "them", [[44, 40], [46, 39], [48, 38]]),
      P(7, "them", [[58, 28], [58, 28], [58, 28]]), P(11, "them", [[58, 36], [58, 36], [58, 36]]),
      B([[44, 24], [46, 25], [44, 32]]),
    ] },
  },
  {
    id: "wein-2v2-four-goals", name: "2v2 on Four Goals", cat: "Attacking", level: "beg", dur: 10, players: 4,
    source: "Wein — Spielintelligenz im Fußball (l4-27 games 3-4, PDF pp. 142-149)",
    why: "Two pairs, four goals: each pair has two goals to attack and two to defend, so the game keeps asking which side is less covered.",
    points: ["2v2 on four goals in a 15 x 15 m field (Wein's example size; the diagram is a schematic sketch, not to scale, and goal positions are illustrative)", "Four periods of three minutes (Wein, PDF p. 142)", "Change direction and tempo to create the overload, shield the ball, break out on the less-covered side", "Disguise the direction of the pass or dribble"],
    anim: { duration: 5, view: { x: 24, y: 12, w: 52, h: 40 }, entities: [
      { type: "zone", rect: [35, 17, 30, 30] },
      C(35, 22), C(35, 27), C(35, 37), C(35, 42), C(65, 22), C(65, 27), C(65, 37), C(65, 42),
      { type: "zone", rect: [34.2, 22, 1.6, 5] }, { type: "zone", rect: [34.2, 37, 1.6, 5] }, { type: "zone", rect: [64.2, 22, 1.6, 5] }, { type: "zone", rect: [64.2, 37, 1.6, 5] },
      P(1, "us", [[44, 24], [48, 26], [54, 25]]), P(2, "us", [[44, 40], [49, 38], [56, 38]]),
      P(1, "them", [[56, 32], [52, 30], [48, 28]]), P(2, "them", [[56, 36], [52, 36], [50, 34]]),
      B([[44, 24], [48, 26], [54, 25]]),
    ] },
  },
  {
    id: "ycc-counter-cones", name: "Counter-Attack Cones 4v4 + 2 GK", cat: "Attacking", level: "int", dur: 10, players: 10,
    source: "Youth Football Coaching 101, session 72 (l4-3, printed p. 93)",
    why: "After a goal the scorer must fetch a cone from behind the goal, so the other team has a temporary 4v3 to counter quickly.",
    points: ["4v4 plus two goalkeepers in about 40 x 30 m; four small cones behind each goal (the book's numbers are examples to adapt; the diagram is a schematic sketch, not to scale)", "After scoring, the scorer fetches a cone from behind that goal, places it behind their own goal and may not touch the ball until it is placed", "The team with most cones after ten minutes wins", "Ask: can the conceding team counter quickly? can the other team organise before their player returns?"],
    anim: { duration: 5, view: { x: 14, y: 10, w: 64, h: 44 }, entities: [
      { type: "zone", rect: [25, 18, 40, 30] },
      { type: "zone", rect: [24, 29, 2, 8] }, { type: "zone", rect: [64, 29, 2, 8] },
      C(25, 29), C(25, 37), C(65, 29), C(65, 37),
      C(21, 30), C(21, 32), C(21, 34), C(21, 36), C(69, 30), C(69, 32), C(69, 34), C(69, 36),
      P("GK", "us", [[26.5, 33], [26.5, 34], [26.5, 33]]), P("GK", "them", [[63.5, 33], [63.5, 33], [63.5, 33]]),
      P(1, "us", [[62, 33], [69, 28], [24, 43]], [0, 0.35, 1]),
      P(2, "us", [[34, 26], [33, 28], [32, 28]]), P(3, "us", [[34, 33], [33, 33], [32, 33]]), P(4, "us", [[34, 40], [33, 38], [32, 38]]),
      P(1, "them", [[50, 22], [44, 24], [38, 26]]), P(2, "them", [[52, 29], [44, 30], [37, 31]]), P(3, "them", [[52, 37], [44, 36], [37, 36]]), P(4, "them", [[50, 44], [44, 42], [38, 40]]),
      B([[50, 29], [44, 30], [37, 31]]),
    ] },
  },
  {
    id: "ycc-ten-pass", name: "Ten-Pass Total Football 4v4", cat: "Possession", level: "int", dur: 10, players: 8,
    source: "Youth Football Coaching 101, session 81 (l4-5, PDF p. 103)",
    why: "Five unopposed passes, then an opponent presses; ten passes earn a first-time shot or a team advance, and play switches toward the less defended goal.",
    points: ["4v4 in split halves, as printed (the page's progressions continue beyond the cited text; the diagram is a schematic sketch, not to scale)", "Five unopposed passes, then an opponent presses", "Ten passes earn a first-time shot from the own half or a team advance", "Switch play toward the less defended goal"],
    anim: { duration: 5, view: { x: 20, y: 12, w: 60, h: 40 }, entities: [
      { type: "zone", rect: [25, 17, 25, 30] }, { type: "zone", rect: [50, 17, 25, 30] },
      P(1, "us", [[28, 24], [29, 25], [30, 26]]), P(2, "us", [[26, 40], [28, 39], [30, 38]]), P(3, "us", [[38, 30], [38, 31], [38, 32]]), P(4, "us", [[38, 38], [37, 37], [36, 36]]),
      P(1, "them", [[62, 24], [60, 25], [58, 26]]), P(2, "them", [[64, 40], [62, 39], [60, 38]]), P(3, "them", [[54, 30], [52, 30], [50, 30]]), P(4, "them", [[54, 38], [52, 37], [50, 36]]),
      B([[28, 24], [38, 31], [26, 40], [38, 37]], [0, 0.4, 0.7, 1]),
    ] },
  },
];

const CATS = ["All", "Possession", "Passing", "Attacking", "Defending", "Finishing"];
const LEVEL_LABEL = { beg: "Beginner", int: "Intermediate", adv: "Advanced" };

function renderDrills(container, filter = "All") {
  const list = DRILLS.filter(d => filter === "All" || d.cat === filter);
  container.innerHTML = `
    <div class="page">
      <h1>Drill Library</h1>
      <p class="sub">Animated drills and concepts — watch it, then coach it.</p>
      <div class="chip-row" style="margin-top:12px">
        ${CATS.map(c => `<button class="chip ${c === filter ? "active" : ""}" data-cat="${c}">${c}</button>`).join("")}
      </div>
      <div class="drill-grid" style="margin-top:6px">
        ${list.map(d => `
          <button class="drill-card" data-drill="${d.id}">
            <span class="thumb">${Anim.thumb(d.anim)}</span>
            <span class="drill-meta">
              <strong>${d.name}</strong>
              <span>${d.cat} · ${d.players} players · <span class="badge ${d.level}">${LEVEL_LABEL[d.level]}</span></span>
              ${d.source ? `<span style="color:var(--green);font-size:10.5px">📖 ${d.source}</span>` : ""}
            </span>
          </button>`).join("")}
      </div>
    </div>`;
  container.querySelectorAll(".chip").forEach(c => c.addEventListener("click", () => renderDrills(container, c.dataset.cat)));
  container.querySelectorAll(".drill-card").forEach(c => c.addEventListener("click", () => openDrill(c.dataset.drill)));
}

function openDrill(id) {
  const d = DRILLS.find(x => x.id === id);
  const modal = document.getElementById("modal");
  const card = document.getElementById("modal-card");
  card.innerHTML = `
    <div class="modal-head">
      <div>
        <h2>${d.name}</h2>
        <p class="sub">${d.cat} · ${d.players} players · ${LEVEL_LABEL[d.level]}${d.source ? ` · 📖 ${d.source}` : ""}</p>
      </div>
      <button class="close-btn" id="modal-close">✕</button>
    </div>
    <p style="font-size:14px;color:var(--text)">${d.why}</p>
    <div class="stage-wrap" id="drill-stage" style="margin-top:12px"></div>
    <div class="controls">
      <button class="play-btn" id="d-play"><svg viewBox="0 0 24 24"><path d="M8 5v14l11-7z"/></svg></button>
      <input type="range" class="scrub" id="d-scrub" min="0" max="1000" value="0" />
      <button class="speed-btn" id="d-speed">1×</button>
    </div>
    <h2 style="margin:14px 0 4px">Coaching points</h2>
    <ul class="points">${d.points.map(p => `<li>${p}</li>`).join("")}</ul>
    ${typeof DrillLinks !== "undefined" ? DrillLinks.modalSectionHTML(d, (id) => { const hit = typeof TRACKS !== "undefined" ? TRACKS.flatMap(t => t.lessons).find(l => l.id === id) : null; return hit ? hit.name : id; }) : ""}
  `;
  modal.hidden = false;
  if (typeof DrillLinks !== "undefined" && typeof openLesson !== "undefined") DrillLinks.bindModalSection(card, openLesson);
  Anim.destroyAll();
  const stage = card.querySelector("#drill-stage");
  const inst = Anim.render(stage, d.anim);
  const playBtn = card.querySelector("#d-play");
  const scrub = card.querySelector("#d-scrub");
  const setIcon = () => playBtn.innerHTML = inst.playing
    ? '<svg viewBox="0 0 24 24"><path d="M6 5h4v14H6zM14 5h4v14h-4z"/></svg>'
    : '<svg viewBox="0 0 24 24"><path d="M8 5v14l11-7z"/></svg>';
  setIcon();
  playBtn.addEventListener("click", () => { inst.setPlaying(!inst.playing); setIcon(); });
  playBtn.state = inst;
  inst.playing = inst.playing;
  inst._playingGetter = () => inst.playing;
  inst.onframe = (f) => { scrub.value = Math.round(f * 1000); };
  scrub.addEventListener("input", () => { inst.setPlaying(false); setIcon(); inst.setT(scrub.value / 1000); });
  card.querySelector("#d-speed").addEventListener("click", (e) => {
    const next = inst.speed >= 1.5 ? 0.5 : inst.speed + 0.5;
    inst.speed = next; e.target.textContent = next + "×";
  });
  card.querySelector("#modal-close").addEventListener("click", () => { inst.destroy(); modal.hidden = true; });
  modal.addEventListener("click", (e) => { if (e.target === modal) { inst.destroy(); modal.hidden = true; } }, { once: true });
}
