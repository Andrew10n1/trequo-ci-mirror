/* Put the verdict card just below the sticky top bar so it is not hidden behind it. */
function dtShowFeedback(root) {
  const card = root.querySelector(".dt-fb");
  if (!card) { window.scrollTo({ top: 0 }); return; }
  const bar = document.querySelector(".topbar");
  const offset = (bar ? bar.getBoundingClientRect().height : 0) + 8;
  window.scrollTo({ top: Math.max(0, card.getBoundingClientRect().top + window.scrollY - offset) });
}

/* Decision Trainer UI (Nov 25 2026, Instinct). Freeze-frame, choose, give reasoning, get feedback, revisit. */
const dtEsc = (v) => String(v == null ? "" : v).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");

function dtPitch(sc) {
  const id = "dt-" + sc.id;
  const base = pitchSVG(id);
  const arrows = (sc.arrows || []).map(a => `<line x1="${a.x1}" y1="${a.y1}" x2="${a.x2}" y2="${a.y2}" stroke="${a.c}" stroke-width="0.7" stroke-dasharray="1.6 1.2" marker-end="url(#dt-arr)"/>`).join("");
  const dots = sc.players.map(p => {
    const col = p.t === "us" ? "#2fe37a" : "#ff5470";
    const ring = p.you ? `<circle cx="${p.x}" cy="${p.y}" r="3.9" fill="none" stroke="#d4f74a" stroke-width="0.6"/>` : "";
    const ball = p.ball ? `<circle cx="${p.x + 2.6}" cy="${p.y - 2.6}" r="1.1" fill="#fff" stroke="#000" stroke-width="0.25"/>` : "";
    return `${ring}<circle cx="${p.x}" cy="${p.y}" r="2.6" fill="${col}" stroke="rgba(0,0,0,0.55)" stroke-width="0.3"/><text x="${p.x}" y="${p.y + 1}" text-anchor="middle" font-size="2.6" font-weight="700" fill="#04120a">${dtEsc(p.l)}</text>${ball}`;
  }).join("");
  const layer = `<defs><marker id="dt-arr" markerWidth="4" markerHeight="4" refX="3" refY="2" orient="auto"><path d="M0,0 L4,2 L0,4 z" fill="#ffb03d"/></marker></defs>${arrows}${dots}`;
  return base.replace("</svg>", layer + "</svg>");
}

/* Seeded shuffle (Nov 25 2026, Instinct). Authoring put the strong option and the key cues first, so list order gave the answer away. */
function dtShuffle(list, seed) {
  let a = seed >>> 0;
  const rnd = () => { a = (a + 0x6D2B79F5) >>> 0; let t = a; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
  const out = list.slice();
  for (let i = out.length - 1; i > 0; i--) { const j = Math.floor(rnd() * (i + 1)); [out[i], out[j]] = [out[j], out[i]]; }
  return out;
}

function renderDecision(container) {
  DecisionEngine.load();
  let sid = (DecisionEngine.queue()[0] || DecisionEngine.scenarios[0]).id;
  let step = "choose"; // choose -> feedback
  let draft = { option: null, cues: [], reasoning: "" };
  let result = null, coach = "";
  const newSeed = () => (Math.random() * 4294967296) >>> 0;
  let seed = newSeed(); // same order while the learner retries one situation, fresh order for a new one

  const root = document.createElement("div");
  root.className = "page dt";
  container.innerHTML = "";
  container.appendChild(root);

  const paint = () => {
    const sc = DecisionEngine.get(sid);
    const prog = DecisionEngine.progress();
    const last = DecisionEngine.last(sid);
    root.innerHTML = `
      <h1>Decision Trainer</h1>
      <p class="sub">A moment is frozen. Decide, say why, then see the trade-offs. ${prog.tried}/${prog.total} situations tried${prog.struggle.length ? ` · ${prog.struggle.length} to revisit` : ""}.</p>
      <div class="chip-row" id="dt-list">${DecisionEngine.scenarios.map(s => `<button class="chip ${s.id === sid ? "active" : ""}" data-sc="${s.id}">${dtEsc(s.theme)}${DecisionEngine.isDue(s.id) && DecisionEngine.last(s.id) ? " ↻" : ""}</button>`).join("")}</div>
      <div class="card section dt-card">
        <h2>${dtEsc(sc.title)}</h2>
        <div class="stage-wrap dt-pitch">${dtPitch(sc)}</div>
        <p class="dt-legend"><span class="dt-k us"></span>Your team <span class="dt-k them"></span>Opponent <span class="dt-k you"></span>You</p>
        <p class="dt-setup">${dtEsc(sc.setup)}</p>
        <p class="dt-q">${dtEsc(sc.question)}</p>
        ${last && step === "choose" ? `<p class="sub">Last time: ${dtEsc(DecisionEngine.get(sid).options.find(o => o.id === last.optionId).t)} (${DECISION_VERDICTS[last.verdict]}).</p>` : ""}
      </div>
      <div id="dt-body"></div>`;
    root.querySelectorAll("[data-sc]").forEach(b => b.addEventListener("click", () => { sid = b.dataset.sc; step = "choose"; draft = { option: null, cues: [], reasoning: "" }; result = null; coach = ""; seed = newSeed(); paint(); }));
    const body = root.querySelector("#dt-body");
    if (step === "choose") body.innerHTML = chooseHtml(sc); else body.innerHTML = feedbackHtml(sc);
    if (step === "choose") bindChoose(sc, body); else bindFeedback(sc, body);
  };

  const chooseHtml = (sc) => `
    <div class="card section">
      <h2>1. What do you notice?</h2>
      <p class="sub">Tick the cues that matter for this decision. Some do not.</p>
      <div class="dt-opts">${dtShuffle(sc.cues, seed).map(c => `<label class="dt-opt"><input type="checkbox" data-cue="${c.id}" ${draft.cues.includes(c.id) ? "checked" : ""}/><span>${dtEsc(c.t)}</span></label>`).join("")}</div>
    </div>
    <div class="card section">
      <h2>2. What do you do?</h2>
      <div class="dt-opts">${dtShuffle(sc.options, seed + 1).map(o => `<label class="dt-opt"><input type="radio" name="dt-o" data-opt="${o.id}" ${draft.option === o.id ? "checked" : ""}/><span>${dtEsc(o.t)}</span></label>`).join("")}</div>
    </div>
    <div class="card section">
      <h2>3. Why?</h2>
      <textarea id="dt-why" class="dt-text" rows="3" placeholder="Your reasoning, including what could go wrong…">${dtEsc(draft.reasoning)}</textarea>
      <p class="dt-err" id="dt-err" role="alert"></p>
      <button class="tool-btn active" id="dt-go">See feedback</button>
    </div>`;

  const bindChoose = (sc, body) => {
    body.querySelectorAll("[data-cue]").forEach(i => i.addEventListener("change", () => { draft.cues = [...body.querySelectorAll("[data-cue]:checked")].map(x => x.dataset.cue); }));
    body.querySelectorAll("[data-opt]").forEach(i => i.addEventListener("change", () => { draft.option = i.dataset.opt; }));
    body.querySelector("#dt-why").addEventListener("input", (e) => { draft.reasoning = e.target.value; });
    body.querySelector("#dt-go").addEventListener("click", () => {
      const err = body.querySelector("#dt-err");
      if (!draft.option) { err.textContent = "Pick what you would do."; return; }
      try { result = DecisionEngine.record(sid, draft.option, draft.cues, draft.reasoning); step = "feedback"; paint(); dtShowFeedback(document); }
      catch (e) { err.textContent = e.message; }
    });
  };

  const feedbackHtml = (sc) => {
    const fb = result.feedback, a = result.attempt;
    const mine = sc.options.find(o => o.id === a.optionId);
    return `
    <div class="card section dt-fb ${fb.verdict}">
      <h2>${dtEsc(fb.verdictLabel)}</h2>
      <p><b>Your choice:</b> ${dtEsc(mine.t)}</p>
      <p>${dtEsc(fb.why)}</p>
      <p class="sub"><b>Cost:</b> ${dtEsc(fb.cost)}</p>
    </div>
    <div class="card section">
      <h2>What you read</h2>
      <p class="sub">Cue reading: ${fb.cueReading}.</p>
      ${fb.cues.noticed.map(c => `<p class="dt-ok">✓ ${dtEsc(c.t)}<br><span class="sub">${dtEsc(c.why)}</span></p>`).join("")}
      ${fb.cues.missed.map(c => `<p class="dt-miss">✗ Missed: ${dtEsc(c.t)}<br><span class="sub">${dtEsc(c.why)}</span></p>`).join("")}
      ${fb.cues.distractors.map(c => `<p class="dt-miss">• Not relevant: ${dtEsc(c.t)}</p>`).join("")}
    </div>
    ${fb.prompts.length ? `<div class="card section"><h2>Think again</h2>${fb.prompts.map(p => `<p class="dt-prompt">${dtEsc(p)}</p>`).join("")}</div>` : ""}
    <div class="card section">
      <h2>The other options</h2>
      ${fb.alternatives.map(o => `<div class="dt-alt ${o.v}"><b>${dtEsc(o.label)}</b>: ${dtEsc(o.t)}<br><span class="sub">${dtEsc(o.why)} Cost: ${dtEsc(o.cost)}</span></div>`).join("")}
      <p class="sub dt-limits">${dtEsc(fb.limits)}</p>
    </div>
    <div class="card section">
      <h2>Where this comes from</h2>
      <p class="sub">Checked against claims verified in the Trequo source review:</p>
      ${fb.sources.map(x => `<div class="dt-alt"><b>${dtEsc(x.backs)}</b><br><span class="sub">${dtEsc(x.ref)}</span></div>`).join("")}
      <p class="sub"><b>Coach judgment, not from the books:</b> ${dtEsc(fb.judgment)}</p>
    </div>
    <div class="card section">
      <h2>Challenge me</h2>
      <p class="sub">Ask Coach K to argue with your reasoning (online, uses the existing tutor).</p>
      <button class="tool-btn" id="dt-ask">Ask Coach K to challenge it</button>
      <div class="tmsg assistant dt-coach" id="dt-coach" ${coach ? "" : "hidden"}>${dtEsc(coach).replace(/\n/g, "<br>")}</div>
    </div>
    <div class="toolbar"><button class="tool-btn" id="dt-redo">Try again</button><button class="tool-btn active" id="dt-next">Next situation</button></div>
    <p class="sub">${DECISION_BOXES[a.box] ? `Revisit scheduled in ${DECISION_BOXES[a.box]} day(s).` : "This one comes back first in your queue, because the fit or the cue reading was not strong."}</p>`;
  };

  const bindFeedback = (sc, body) => {
    body.querySelector("#dt-redo").addEventListener("click", () => { step = "choose"; coach = ""; paint(); });
    body.querySelector("#dt-next").addEventListener("click", () => {
      const q = DecisionEngine.queue().filter(s => s.id !== sid);
      sid = (q[0] || DecisionEngine.scenarios.find(s => s.id !== sid)).id;
      step = "choose"; draft = { option: null, cues: [], reasoning: "" }; result = null; coach = ""; seed = newSeed(); paint(); window.scrollTo({ top: 0 });
    });
    body.querySelector("#dt-ask").addEventListener("click", async () => {
      const box = body.querySelector("#dt-coach"); box.hidden = false; box.textContent = "…";
      try {
        const res = await fetch("/api/tutor", { method: "POST", headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ messages: [{ role: "user", content: DecisionEngine.coachSummary(sid) }], mode: "challenger" }) });
        const data = await res.json();
        coach = data.reply || "Coach K is unavailable right now.";
      } catch { coach = "Can't reach Coach K right now. Try the written prompts above."; }
      box.innerHTML = dtEsc(coach).replace(/\n/g, "<br>");
    });
  };

  paint();
}
