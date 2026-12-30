/* PitchCraft player development and welfare - logic and UI (Instinct, 2026-11-25).
   Stores coach-written notes locally on this device only. Aliases, not real names. */
const PD_KEY = "pitchcraft.playerdev.v1";

const PlayerDev = {
  players: [],
  safeguarding: {},
  load() {
    try {
      const d = JSON.parse(localStorage.getItem(PD_KEY));
      if (d) { this.players = Array.isArray(d.players) ? d.players.filter(p=>p&&typeof p==="object") : []; this.safeguarding = (d.safeguarding&&typeof d.safeguarding==="object") ? d.safeguarding : {}; }
    } catch {}
  },
  /* Returns true when stored. Storage can be full or blocked (private mode), so tell the coach instead of failing silently. */
  save() {
    try {
      localStorage.setItem(PD_KEY, JSON.stringify({ players: this.players, safeguarding: this.safeguarding }));
      return true;
    } catch (e) {
      const m = document.getElementById && document.getElementById("pd-save");
      if (m) m.textContent = "Could not save on this device (storage full or blocked). Your changes will be lost when you leave this page. Use Export JSON to keep them.";
      return false;
    }
  },
};

/* Simple reminder filter for obvious personal data. It is NOT privacy protection: it misses
   plenty (free text can still be sensitive). The real controls are aliases, local-only storage,
   export, delete and clear-all. Returns { ok, reason }. */
function pdCheckText(text) {
  const t = String(text || "").trim();
  if (!t) return { ok: false, reason: "Enter something." };
  if (/[\w.+-]+@[\w-]+\.[\w.]+/.test(t)) return { ok: false, reason: "Looks like an email address. Do not store contact details here." };
  if (/\+?\d[\d\s().-]{7,}\d/.test(t)) return { ok: false, reason: "Looks like a phone number or date. Do not store contact details or birth dates here." };
  if (/\b(diagnos|adhd|autis|asthma|diabet|epilep|anorex|bulimi|depress|anxiety disorder|medicat|self[- ]harm)/i.test(t)) return { ok: false, reason: "Looks like health information. Do not store health details here. Speak to parents and the right professional." };
  return { ok: true };
}
function pdCheckAlias(alias) {
  if (typeof alias !== "string") return { ok: false, reason: "Enter an alias." };
  const base = pdCheckText(alias);
  if (!base.ok) return base;
  const a = String(alias ?? "").trim();
  if (a.length > 20) return { ok: false, reason: "Use a short alias or initials (20 characters max)." };
  if (/^[A-Z][a-z]+ [A-Z][a-z]+$/.test(a)) return { ok: false, reason: "Looks like a full name. Use initials or a nickname only you understand, like 'Player 7'." };
  return { ok: true };
}

function pdAddPlayer(alias, ageBand) {
  const c = pdCheckAlias(alias);
  if (!c.ok) return c;
  if (!PD_AGE_BANDS.some((b) => b.id === ageBand)) return { ok: false, reason: "Choose an age group." };
  PlayerDev.players.push({ id: "p" + Date.now().toString(36) + PlayerDev.players.length, alias: alias.trim(), ageBand, goals: [], playerGoal: "", checkins: [], reviewNote: "" });
  PlayerDev.save();
  return { ok: true };
}

function pdOpenGoals(player) { return player.goals.filter((g) => g.status !== "done").length; }

function pdAddGoal(player, area, text) {
  const c = pdCheckText(text);
  if (!c.ok) return c;
  if (!PD_FOCUS_AREAS.some((f) => f.id === area)) return { ok: false, reason: "Choose a focus area." };
  if (pdOpenGoals(player) >= 3) return { ok: false, reason: "Keep to 3 open goals at a time. Mark one done or delete one first." };
  player.goals.push({ area, text: text.trim(), status: "open" });
  PlayerDev.save();
  return { ok: true };
}

function pdAddCheckin(player, input) { const { enjoyment, fact, interpretation, nextStep } = input || {};
  for (const t of [fact, interpretation, nextStep]) {
    if (t !== undefined && t !== null && t !== "") { if (typeof t !== "string") return { ok: false, reason: "Write it in words." }; const c = pdCheckText(t); if (!c.ok) return c; }
  }
  const e = Number(enjoyment);
  if (!Number.isInteger(e) || e < 1 || e > 5) return { ok: false, reason: "Rate enjoyment 1 to 5." };
  if (typeof fact !== "string" || !fact.trim()) return { ok: false, reason: "Write what you saw (a fact)." };
  player.checkins.push({ enjoyment: e, fact: fact.trim(), interpretation: (interpretation || "").trim(), nextStep: (nextStep || "").trim(), at: new Date().toISOString().slice(0, 10) });
  PlayerDev.save();
  return { ok: true };
}

/* Conversation prompts from the last check-ins. Not a score and not a diagnosis. */
function pdEnjoymentTrend(player) {
  const c = player.checkins.slice(-3).map((x) => x.enjoyment);
  if (c.length < 2) return { label: "Not enough check-ins yet", prompt: "Add a few check-ins before reading anything into the numbers." };
  const low = c.filter((x) => x <= 2).length;
  if (c.length >= 2 && low >= 2) return { label: "Low enjoyment more than once", prompt: "Talk with the player about how training feels. Look at load, pressure and your own role in it. If it sounds like more than football, tell their parents or your welfare contact." };
  if (c[c.length - 1] < c[0] - 1) return { label: "Dropping", prompt: "Ask open questions. A single drop can be anything, so listen before explaining it." };
  return { label: "Steady or rising", prompt: "Keep checking in. Ask what is helping." };
}

/* Weekly load conversation check. Not medical clearance, not injury prediction, no limits.
   Flags only restate the two AAP 2016 time-off points (via the AAP News summary) and ask about other teams. */
function pdLoadCheck(input) { const { restDays = 7, weeksOffMainSportThisYear = 0, otherTeams = 0 } = input || {};
  const flags = [];
  if (![restDays,weeksOffMainSportThisYear,otherTeams].every(Number.isFinite)) flags.push({ level: "ask", text: "Load numbers are missing or unreadable, so nothing can be read from them. Ask the player how the week really looks.", basis: "Coach judgement" });
  if (restDays < 1) flags.push({ level: "ask", text: "No full day off football in a typical week. The AAP summary suggests one or two days off per week. Check the week plan.", basis: "AAP 2016 (News summary)" });
  if (weeksOffMainSportThisYear < 12) flags.push({ level: "ask", text: "Under about three months a year off football. The AAP summary suggests at least three months, in blocks of one month. Check the season plan.", basis: "AAP 2016 (News summary)" });
  if (otherTeams > 0) flags.push({ level: "ask", text: "Players are also on other teams. Ask how much they really do in total.", basis: "IOC 2015 (overuse from disproportionate load)" });
  if (!flags.length) flags.push({ level: "ok", text: "Nothing stands out from these three numbers. They say nothing about how players feel or whether they are fit to play, so still ask them.", basis: "Coach judgement" });
  return flags;
}

function pdDeleteGoal(player, i) { if (!Number.isInteger(i) || i < 0 || i >= player.goals.length) return; player.goals.splice(i, 1); PlayerDev.save(); }
function pdEditGoal(player, i, text) {
  const c = pdCheckText(text); if (!c.ok) return c;
  if (!player.goals[i]) return { ok: false, reason: "That goal no longer exists." };
  player.goals[i].text = String(text).trim(); PlayerDev.save(); return { ok: true };
}
function pdToggleGoal(player, i) {
  const g = player.goals[i];
  if (!g) return { ok: false, reason: "That goal no longer exists." };
  if (g.status === "done" && pdOpenGoals(player) >= 3) return { ok: false, reason: "Keep to 3 open goals at a time. Mark one done or delete one first." };
  g.status = g.status === "done" ? "open" : "done";
  PlayerDev.save();
  return { ok: true };
}
function pdDeleteCheckin(player, i) { if (!Number.isInteger(i) || i < 0 || i >= player.checkins.length) return; player.checkins.splice(i, 1); PlayerDev.save(); }
function pdDeletePlayer(id) { PlayerDev.players = PlayerDev.players.filter((x) => x.id !== id); PlayerDev.save(); }
function pdClearAll() { PlayerDev.players = []; PlayerDev.safeguarding = {}; localStorage.removeItem(PD_KEY); }
function pdExportJSON() { return JSON.stringify({ app: "pitchcraft-player-development", exported: new Date().toISOString().slice(0, 10), players: PlayerDev.players, safeguarding: PlayerDev.safeguarding }, null, 2); }

function pdSafeguardingProgress() {
  const done = PD_SAFEGUARDING.filter((s) => PlayerDev.safeguarding[s.id]).length;
  return { done, total: PD_SAFEGUARDING.length };
}

/* Plain-text summary a coach can share with the player/parents. Contains only entered notes. */
function pdPlanText(player) {
  const band = PD_AGE_BANDS.find((b) => b.id === player.ageBand);
  const lines = [`Development plan: ${player.alias} (${band ? band.label : ""})`, `Player's own goal: ${player.playerGoal || "(not set yet)"}`, "Focus:"];
  if (!player.goals.length) lines.push("- (none yet)");
  player.goals.forEach((g) => lines.push(`- ${g.area}: ${g.text}`));
  lines.push("Planned review: " + (player.reviewNote || "(not set)"));
  return lines.join("\n");
}

/* Copy plan text and say what happened. The text holds only what the coach typed, so remind them who should see it. */
function pdCopyPlan(player, msgEl) {
  const text = pdPlanText(player);
  const say = (m) => { if (msgEl) msgEl.textContent = m; };
  const warn = " It contains only what you typed. Share it only with people who should see it, not over insecure channels.";
  if (!navigator.clipboard || !navigator.clipboard.writeText) { say("Copy is not available here. Select the plan text from Export JSON instead."); return Promise.resolve(false); }
  return navigator.clipboard.writeText(text).then(
    () => { say("Plan text copied." + warn); return true; },
    () => { say("Could not copy. Check browser permissions or use Export JSON."); return false; }
  );
}

function pdEsc(s) { return String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c])); }
function pdSrcLinks(ids) {
  return ids.map((i) => PD_SOURCES[i] ? `<a href="${pdEsc(PD_SOURCES[i].url)}" target="_blank" rel="noopener">${pdEsc(PD_SOURCES[i].title.split("(")[0].trim())}</a>` : "").join(" · ");
}

function renderPlayerDevelopment(container) {
  PlayerDev.load();
  const prog = pdSafeguardingProgress();
  container.innerHTML = `
  <div class="page pd">
    <h1>Player development &amp; welfare</h1>
    <p class="sub">Plan one step at a time, check how players feel, and keep welfare in view. Notes stay on this device. Use aliases or initials only.</p>
    <div class="card pd-warn"><strong>Not a compliance tool.</strong> This does not replace your federation's safeguarding rules, required training or checks, or advice from medical professionals. Never enter names, contact details, birth dates or health information.</div>

    <div class="card"><h2>Players (aliases)</h2>
      <div class="inline-form pd-form">
        <input type="text" id="pd-alias" maxlength="20" placeholder="Alias, e.g. Player 7" aria-label="Player alias"/>
        <select id="pd-age" aria-label="Age group">${PD_AGE_BANDS.map((b) => `<option value="${b.id}">${b.label}</option>`).join("")}</select>
        <button class="tool-btn" id="pd-add">Add</button>
      </div>
      <p class="pd-err" id="pd-err" role="alert"></p>
      <p class="pd-err" id="pd-save" role="alert"></p>
      <p class="sub" id="pd-msg" role="status"></p>
      <div id="pd-list"></div>
    </div>

    <div class="card"><h2>Weekly load conversation check</h2>
      <p class="sub">Questions to ask players and parents. Not limits, not medical clearance, not injury prediction.</p>
      <ul class="pd-ul">${PD_LOAD_QUESTIONS.map((x) => `<li>${pdEsc(x.q)} <small>${pdSrcLinks(x.src)}</small></li>`).join("")}</ul>
      <div class="pd-grid">
        <label>Full days off football per week<input type="number" min="0" max="7" value="2" id="ld-r"/></label>
        <label>Weeks off football per year<input type="number" min="0" max="52" value="8" id="ld-w"/></label>
        <label>Other teams<input type="number" min="0" max="5" value="0" id="ld-o"/></label>
      </div>
      <button class="tool-btn" id="ld-run" style="margin-top:10px">Check</button>
      <div id="ld-out"></div>
    </div>

    <div class="card"><h2>Safeguarding self-check <span class="pd-pill">${prog.done}/${prog.total}</span></h2>
      <p class="sub">Reflection prompts, not a certificate. Rules differ by country and club.</p>
      ${PD_SAFEGUARDING.map((s) => `<label class="pd-check"><input type="checkbox" data-sg="${s.id}" ${PlayerDev.safeguarding[s.id] ? "checked" : ""}/><span>${pdEsc(s.q)}<small>${pdEsc(s.why)} ${pdSrcLinks(s.src)}</small></span></label>`).join("")}
    </div>

    <div class="card"><h2>Your data on this device</h2>
      <p class="sub">Everything here is stored only in this browser. Free-text notes can still be sensitive even with aliases: write only what you would be comfortable showing a parent. The input filter catches a few obvious things and is not privacy protection.</p>
      <div class="pd-actions"><button class="tool-btn" id="pd-export">Export JSON</button><button class="tool-btn danger" id="pd-clear">Clear everything</button></div>
    </div>

    <div class="card"><h2>Know your limits</h2>
      <ul class="pd-ul">${PD_HELP_BOUNDARIES.map((b) => `<li>${pdEsc(b)}</li>`).join("")}</ul>
    </div>

    <div class="card"><h2>Sources</h2>
      <ul class="pd-ul">${Object.values(PD_SOURCES).map((s) => `<li><a href="${pdEsc(s.url)}" target="_blank" rel="noopener">${pdEsc(s.title)}</a><small>${pdEsc(s.used)}</small></li>`).join("")}</ul>
    </div>
  </div>`;

  const activeChip = document.querySelector("#hub-chips .chip.active");
  if (activeChip && activeChip.scrollIntoView) activeChip.scrollIntoView({ inline: "centre", block: "nearest" });
  const err = (m) => { const el = container.querySelector("#pd-err"); el.textContent = m || ""; if (m && el.scrollIntoView) el.scrollIntoView({ block: "nearest" }); };
  const list = container.querySelector("#pd-list");
  // Redrawing the list must not throw away what the coach has typed but not saved, or collapse the players they had open.
  // A draft is kept only while the field's saved value is unchanged, so it never overwrites newer saved data.
  function pdCaptureDrafts() {
    const out = {};
    list.querySelectorAll("details.pd-player").forEach((d) => {
      const fields = {};
      d.querySelectorAll("input").forEach((inp, k) => { if (!inp.classList.contains("pd-gedit") && inp.value !== inp.defaultValue) fields[inp.className] = [inp.defaultValue, inp.value]; });
      out[d.dataset.id] = { open: d.open, fields };
    });
    return out;
  }
  function pdRestoreDrafts(saved) {
    list.querySelectorAll("details.pd-player").forEach((d) => {
      const st = saved[d.dataset.id]; if (!st) return;
      if (st.open) d.open = true;
      d.querySelectorAll("input").forEach((inp, k) => {
        const f = st.fields[inp.className];
        if (f && f[0] === inp.defaultValue) inp.value = f[1];
      });
    });
  }
  function drawList(dropFieldsOf) {
    const saved = pdCaptureDrafts();
    if (dropFieldsOf) delete saved[dropFieldsOf];
    drawListInner();
    pdRestoreDrafts(saved);
  }
  function drawListInner() {
    if (!PlayerDev.players.length) { list.innerHTML = '<p class="sub">No players yet. Add an alias above.</p>'; return; }
    list.innerHTML = PlayerDev.players.map((p) => {
      const band = PD_AGE_BANDS.find((b) => b.id === p.ageBand);
      const tr = pdEnjoymentTrend(p);
      return `<details class="pd-player" data-id="${p.id}"><summary><strong>${pdEsc(p.alias)}</strong> · ${band.label} · <span class="pd-pill">${pdEsc(tr.label)}</span></summary>
        <p class="sub">Coach-judgement prompts for this age group, informed by: ${pdSrcLinks(band.src)}. ${pdEsc(band.focus)} ${band.consider.map(pdEsc).join(" ")} Children of the same age mature at very different rates.</p>
        <label class="pd-lbl">Player's own goal (in their words)<input type="text" class="pd-pg" value="${pdEsc(p.playerGoal)}"/></label>
        <div class="pd-goals">${p.goals.map((g, i) => `<div class="pd-goal"><span class="pd-pill">${g.area}</span> <input type="text" class="pd-gedit" data-i="${i}" value="${pdEsc(g.text)}" aria-label="Goal text"/> <button class="tool-btn pd-gtog" data-i="${i}">${g.status === "done" ? "Reopen" : "Done"}</button> <button class="tool-btn danger pd-gdel" data-i="${i}" aria-label="Delete goal">Delete</button></div>`).join("") || '<p class="sub">No focus goals yet (max 3 open).</p>'}</div>
        <div class="inline-form pd-form"><select class="pd-garea">${PD_FOCUS_AREAS.map((f) => `<option value="${f.id}">${f.label}</option>`).join("")}</select><input type="text" class="pd-gtext" placeholder="One small, observable step"/><button class="tool-btn pd-gadd">Add goal</button></div>
        <h3>Check-in</h3>
        <ul class="pd-ul pd-prompts">${PD_REFLECTION_PROMPTS.map((x) => `<li>${pdEsc(x)}</li>`).join("")}</ul>
        <div class="pd-grid"><label>Enjoyment (1-5)<input type="number" min="1" max="5" value="3" class="ci-e"/></label></div>
        <label class="pd-lbl">What I saw (fact)<input type="text" class="ci-f"/></label>
        <label class="pd-lbl">What I think it means<input type="text" class="ci-i"/></label>
        <label class="pd-lbl">Next step agreed<input type="text" class="ci-n"/></label>
        <button class="tool-btn pd-cadd">Save check-in</button>
        <p class="pd-prompt">${pdEsc(tr.prompt)}</p>
        <div class="pd-history">${p.checkins.map((c, i) => `<div class="pd-ci"><span><strong>${c.at}</strong> · enjoyment ${c.enjoyment}/5 · saw: ${pdEsc(c.fact)}${c.interpretation ? " · thinks: " + pdEsc(c.interpretation) : ""}${c.nextStep ? " · next: " + pdEsc(c.nextStep) : ""}</span><button class="tool-btn danger pd-cdel" data-i="${i}" aria-label="Delete check-in">Delete</button></div>`).join("")}</div>
        <label class="pd-lbl">Planned review<input type="text" class="pd-rv" value="${pdEsc(p.reviewNote)}" placeholder="e.g. after 6 sessions"/></label>
        <div class="pd-actions"><button class="tool-btn pd-copy">Copy plan text</button><button class="tool-btn danger pd-del">Delete player</button></div>
      </details>`;
    }).join("");
  }
  drawListInner();

  container.querySelector("#pd-add").onclick = () => {
    const r = pdAddPlayer(container.querySelector("#pd-alias").value, container.querySelector("#pd-age").value);
    if (!r.ok) return err(r.reason);
    err(""); container.querySelector("#pd-alias").value = ""; drawList();
  };
  list.addEventListener("click", (e) => {
    const el = e.target.closest("details"); if (!el) return;
    const p = PlayerDev.players.find((x) => x.id === el.dataset.id); if (!p) return;
    const q = (s) => el.querySelector(s);
    const open = (id) => { drawList(); const n = list.querySelector(`[data-id="${id}"]`); if (n) n.open = true; };
    if (e.target.closest(".pd-gadd")) { const r = pdAddGoal(p, q(".pd-garea").value, q(".pd-gtext").value); if (!r.ok) return err(r.reason); err(""); q(".pd-gtext").value = ""; open(p.id); }
    else if (e.target.closest(".pd-cadd")) { const r = pdAddCheckin(p, { enjoyment: q(".ci-e").value, fact: q(".ci-f").value, interpretation: q(".ci-i").value, nextStep: q(".ci-n").value }); if (!r.ok) return err(r.reason); err(""); q(".ci-f").value = ""; q(".ci-i").value = ""; q(".ci-n").value = ""; q(".ci-e").value = "3"; open(p.id); }
    else if (e.target.closest(".pd-del")) { if (!confirm("Delete this player and all their notes from this device?")) return; pdDeletePlayer(p.id); drawList(p.id); }
    else if (e.target.closest(".pd-gdel")) { pdDeleteGoal(p, Number(e.target.closest(".pd-gdel").dataset.i)); open(p.id); }
    else if (e.target.closest(".pd-gtog")) { const r = pdToggleGoal(p, Number(e.target.closest(".pd-gtog").dataset.i)); if (!r.ok) return err(r.reason); err(""); open(p.id); }
    else if (e.target.closest(".pd-cdel")) { pdDeleteCheckin(p, Number(e.target.closest(".pd-cdel").dataset.i)); open(p.id); }
    else if (e.target.closest(".pd-copy")) { p.playerGoal = q(".pd-pg").value; p.reviewNote = q(".pd-rv").value; PlayerDev.save(); pdCopyPlan(p, container.querySelector("#pd-msg")); }
  });
  list.addEventListener("change", (e) => {
    const el = e.target.closest("details"); if (!el) return;
    const p = PlayerDev.players.find((x) => x.id === el.dataset.id); if (!p) return;
    if (e.target.classList.contains("pd-gedit")) { const r = pdEditGoal(p, Number(e.target.dataset.i), e.target.value); if (!r.ok) { err(r.reason); e.target.value = p.goals[Number(e.target.dataset.i)].text; return; } }
    if (e.target.classList.contains("pd-pg")) { const c = pdCheckText(e.target.value); if (!c.ok) { err(c.reason); e.target.value = p.playerGoal; return; } p.playerGoal = e.target.value.trim(); }
    if (e.target.classList.contains("pd-rv")) { const c = pdCheckText(e.target.value); if (!c.ok) { err(c.reason); e.target.value = p.reviewNote; return; } p.reviewNote = e.target.value.trim(); }
    err(""); PlayerDev.save();
  });
  container.querySelector("#ld-run").onclick = () => {
    const v = (id) => Number(container.querySelector(id).value);
    const fl = pdLoadCheck({ otherTeams: v("#ld-o"), restDays: v("#ld-r"), weeksOffMainSportThisYear: v("#ld-w") });
    container.querySelector("#ld-out").innerHTML = fl.map((f) => `<div class="pd-flag pd-${f.level}">${pdEsc(f.text)}<small>Basis: ${pdEsc(f.basis)}</small></div>`).join("");
  };
  container.querySelector("#pd-export").onclick = () => {
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([pdExportJSON()], { type: "application/json" }));
    a.download = "pitchcraft-player-development.json"; a.click();
  };
  container.querySelector("#pd-clear").onclick = () => {
    if (!confirm("Delete all player notes and safeguarding ticks from this device? This cannot be undone.")) return;
    pdClearAll(); renderPlayerDevelopment(container);
  };
  container.querySelectorAll("[data-sg]").forEach((cb) => cb.addEventListener("change", () => {
    PlayerDev.safeguarding[cb.dataset.sg] = cb.checked; PlayerDev.save();
    container.querySelector(".pd-pill").textContent = `${pdSafeguardingProgress().done}/${PD_SAFEGUARDING.length}`;
  }));
}
