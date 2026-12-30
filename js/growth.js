/* Growth: skill radar chart + session log */

const GROWTH_KEY = "pitchcraft.growth.v1";
const SKILLS = [
  ["technical", "Technical"], ["tactical", "Tactical"], ["physical", "Physical"],
  ["mental", "Mental"], ["leadership", "Leadership"], ["analysis", "Analysis"],
];
const DEFAULT_RATINGS = { technical: 3, tactical: 2, physical: 3, mental: 2, leadership: 3, analysis: 2 };

const TREQUO_BACKUP_KEYS = ["pitchcraft.curr.v1", "pitchcraft.growth.v1", "pitchcraft.lab.v1",
  "pitchcraft.model.v1", "pitchcraft.notebook.v1", "pitchcraft.board.v2", "pitchcraft.session.v1",
  "pitchcraft.match.v1", "pitchcraft.tutor.v1", "pitchcraft.workflow.v1"];

const Growth = {
  ratings: { ...DEFAULT_RATINGS },
  log: [],
  load() {
    try {
      const d = JSON.parse(localStorage.getItem(GROWTH_KEY));
      if (d && typeof d === "object" && !Array.isArray(d)) {
        const saved = d.ratings && typeof d.ratings === "object" ? d.ratings : {};
        this.ratings = { ...DEFAULT_RATINGS };
        for (const [id] of SKILLS) {
          const v = Number(saved[id]);
          if (Number.isFinite(v)) this.ratings[id] = Math.min(5, Math.max(1, Math.round(v)));
        }
        this.log = Array.isArray(d.log)
          ? d.log.filter((l) => l && typeof l.text === "string" && Number.isFinite(l.t))
          : [];
      }
    } catch {}
  },
  /* Restore only known app keys (the file-import path used to write every
     key in the file, including sync credentials / install tokens; the
     cloud-pull path already allowlisted). Throws on a malformed dump and
     writes nothing in that case. Returns the keys restored. */
  importDump(dump, storage) {
    const store = storage || localStorage;
    if (!dump || typeof dump !== "object" || Array.isArray(dump)
      || (dump.app !== "Trequo" && dump.app !== "PitchCraft")
      || !dump.data || typeof dump.data !== "object" || Array.isArray(dump.data)) {
      throw new Error("bad backup file");
    }
    const entries = Object.entries(dump.data).filter(([k]) => TREQUO_BACKUP_KEYS.includes(k));
    for (const [k, v] of entries) store.setItem(k, JSON.stringify(v));
    return entries.map(([k]) => k);
  },
  save() { localStorage.setItem(GROWTH_KEY, JSON.stringify({ ratings: this.ratings, log: this.log })); },
};

/* Audit C-19: imported backup text reaches innerHTML; escape it. */
function escapeHtml(value) {
  return String(value == null ? "" : value)
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;").replace(/'/g, "&#39;");
}

function radarSVG(ratings) {
  const cx = 50, cy = 50, R = 38, n = SKILLS.length;
  const pt = (i, f) => {
    const a = (Math.PI * 2 * i) / n - Math.PI / 2;
    return [cx + Math.cos(a) * R * f, cy + Math.sin(a) * R * f];
  };
  let grid = "";
  for (let ring = 1; ring <= 5; ring++) {
    grid += `<path d="M${SKILLS.map((_, i) => pt(i, ring / 5).join(",")).join(" L")} Z" fill="none" stroke="rgba(255,255,255,${ring === 5 ? 0.25 : 0.1})" stroke-width="0.3"/>`;
  }
  const spokes = SKILLS.map((_, i) => `<line x1="${cx}" y1="${cy}" x2="${pt(i, 1)[0]}" y2="${pt(i, 1)[1]}" stroke="rgba(255,255,255,0.1)" stroke-width="0.3"/>`).join("");
  const labels = SKILLS.map(([id, label], i) => {
    const [x, y] = pt(i, 1.2);
    return `<text x="${x}" y="${y + 1.4}" text-anchor="middle" font-size="3.4" fill="#8b96b5" font-weight="600">${label}</text>`;
  }).join("");
  const poly = SKILLS.map(([id], i) => pt(i, ratings[id] / 5).join(",")).join(" ");
  return `<svg viewBox="0 0 100 100" style="width:100%;display:block">
    <defs><radialGradient id="rg" cx="50%" cy="50%" r="60%">
      <stop offset="0%" stop-color="rgba(47,227,122,0.55)"/><stop offset="100%" stop-color="rgba(47,227,122,0.12)"/>
    </radialGradient></defs>
    ${grid}${spokes}${labels}
    <path d="M${poly} Z" fill="url(#rg)" stroke="#2fe37a" stroke-width="0.8">
      <animate attributeName="opacity" values="0.4;1;0.4" dur="3s" repeatCount="indefinite"/>
    </path>
    ${SKILLS.map(([id], i) => { const [x, y] = pt(i, ratings[id] / 5); return `<circle cx="${x}" cy="${y}" r="1.4" fill="#2fe37a"/>`; }).join("")}
  </svg>`;
}

function renderGrowth(container) {
  Growth.load();
  Workflow.load();
  container.innerHTML = `
    <div class="page">
      <h1>Growth</h1>
      <p class="sub">Track your coaching skills over time — rate yourself honestly.</p>
      <div class="card section" id="growth-workflow"></div>
      <div class="card" style="margin-top:14px" id="radar-wrap"></div>
      <div class="card">
        <h2>Self-rating</h2>
        ${SKILLS.map(([id, label]) => `
          <div class="slider-row">
            <label>${label}</label>
            <input type="range" min="1" max="5" step="1" value="${Growth.ratings[id]}" data-skill="${id}"/>
            <span class="val" id="v-${id}">${Growth.ratings[id]}</span>
          </div>`).join("")}
      </div>
      <div class="card">
        <h2>Session log</h2>
        <div class="inline-form">
          <input type="text" id="log-input" placeholder="What did you work on? e.g. Rondo pressing"/>
          <button id="log-add">Log it</button>
        </div>
        <div id="log-list" style="margin-top:10px"></div>
      </div>
      <div class="card">
        <h2>Backup &amp; restore</h2>
        <p class="sub" style="margin:4px 0 8px">All Trequo data lives on this device. Export it as a file, import it on another.</p>
        <div style="display:flex;gap:8px">
          <button class="tool-btn" id="g-export" style="flex:1">⬇ Export data</button>
          <button class="tool-btn" id="g-import" style="flex:1">⬆ Import data</button>
          <input type="file" id="g-file" accept="application/json" hidden/>
        </div>
      </div>
      <div class="card">
        <h2>Optional cloud sync</h2>
        <p class="sub">Connect an authenticated JSON sync endpoint you control. Trequo sends only its app backup; it does not provision cloud storage.</p>
        <input id="g-cloud-url" type="url" placeholder="https://your-service.example/pitchcraft"
          value="${escapeHtml(localStorage.getItem("pitchcraft.sync.url") || "")}" style="width:100%;margin-top:8px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);padding:9px 12px"/>
        <input id="g-cloud-token" type="password" placeholder="Bearer token"
          value="${escapeHtml(localStorage.getItem("pitchcraft.sync.token") || "")}" style="width:100%;margin-top:8px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);padding:9px 12px"/>
        <div style="display:flex;gap:8px;margin-top:8px">
          <button class="tool-btn" id="g-cloud-push" style="flex:1">⬆ Push</button>
          <button class="tool-btn" id="g-cloud-pull" style="flex:1">⬇ Pull</button>
        </div>
        <p class="sub" id="g-cloud-status" style="margin-top:8px"></p>
      </div>
    </div>`;

  const workflowCard = document.getElementById("growth-workflow");
  const activeCycle = Workflow.active();
  const completedCycles = Workflow.completed();
  if (activeCycle) {
    const completedStages = ["match", "board", "session", "gameModel"].filter((stage) => activeCycle.stages[stage]).length;
    const readyToReflect = Workflow.nextRoute() === "growth";
    workflowCard.innerHTML = `
      <h2>Coaching cycle · ${completedStages}/4 evidence steps</h2>
      <p style="font-size:14px;line-height:1.5;margin-top:6px">${Workflow.escape(activeCycle.problem)}</p>
      <p class="sub" style="margin-top:6px">Match evidence → Board response → Session plan → Game Model${readyToReflect ? " · Ready to reflect" : ""}</p>
      ${readyToReflect ? `
        <textarea id="growth-cycle-reflection" maxlength="1000" placeholder="What would you keep, change or look for next time?" style="width:100%;min-height:72px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.5"></textarea>
        <p class="sub" id="growth-cycle-status" role="status" style="margin-top:6px"></p>
        <button class="tool-btn" id="growth-cycle-complete" style="margin-top:6px">Complete cycle with reflection</button>` : `
        <button class="tool-btn" id="growth-cycle-continue" style="margin-top:8px">Continue to ${Workflow.nextRoute() === "board" ? "Tactical Board" : Workflow.nextRoute() === "session" ? "Session Builder" : "Game Model"} →</button>`}`;
    if (readyToReflect) {
      workflowCard.querySelector("#growth-cycle-complete").addEventListener("click", () => {
        const status = workflowCard.querySelector("#growth-cycle-status");
      { const t = workflowCard.querySelector("#growth-cycle-reflection"); if (t) t.addEventListener("input", () => { status.textContent = ""; }); }
        try {
          const record = Workflow.complete(workflowCard.querySelector("#growth-cycle-reflection").value);
          Growth.log.push({ text: `Coaching cycle completed: ${record.problem}`, t: record.completedAt });
          Growth.save();
          renderGrowth(container);
        } catch (error) {
          status.textContent = error.message;
        }
      });
    } else {
      workflowCard.querySelector("#growth-cycle-continue").addEventListener("click", () => App.navigate(Workflow.nextRoute()));
    }
  } else {
    workflowCard.innerHTML = `
      <h2>Coaching cycles</h2>
      <p class="sub" style="margin-top:6px">${completedCycles.length
        ? `${completedCycles.length} completed cycle${completedCycles.length === 1 ? "" : "s"}. These are saved practice artifacts and reflections, not an AI-graded mastery score.`
        : "No coaching cycles yet. Start from Match Study to connect match evidence to a practical response."}</p>`;
  }
  if (completedCycles.length) {
    workflowCard.insertAdjacentHTML("beforeend", completedCycles.slice(0, 5).map((cycle) => {
      const id = Workflow.escape(cycle.id);
      const assessment = cycle.assessment && typeof cycle.assessment === "object" ? cycle.assessment : null;
      const rubric = assessment?.rubric && typeof assessment.rubric === "object" ? assessment.rubric : null;
      return `
        <div class="card" data-cycle-card="${id}" style="margin-top:10px">
          <strong>${Workflow.escape(cycle.problem)}</strong>
          <p class="sub" style="margin-top:4px">Reflection: ${Workflow.escape(cycle.reflection)}</p>
          <p class="sub">${new Date(cycle.completedAt).toLocaleDateString([], { month: "short", day: "numeric" })}</p>
          ${assessment ? `
            ${rubric ? `<p class="sub" style="margin-top:8px">Application ${Workflow.escape(rubric.application)}/10 · Reasoning ${Workflow.escape(rubric.reasoning)}/10 · Evidence ${Workflow.escape(rubric.evidence)}/10 · Transfer ${Workflow.escape(rubric.transfer)}/10</p>` : ""}
            <p style="font-size:13.5px;line-height:1.55">${Workflow.escape(assessment.feedback)}</p>
            <p class="sub">Coaching feedback only; not a mastery score or pass/fail decision.</p>` : ""}
          <label class="sub" style="display:block;margin-top:8px">Changed-condition scenario
            <textarea data-cycle-scenario="${id}" maxlength="500" placeholder="Change a key condition: opponent press, available space, or player numbers" style="width:100%;min-height:64px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:10px;margin-top:4px">${Workflow.escape(assessment?.scenario)}</textarea>
          </label>
          <label class="sub" style="display:block;margin-top:6px">How would you adapt?
            <textarea data-cycle-response="${id}" maxlength="700" placeholder="Explain what changes and which evidence would guide you" style="width:100%;min-height:72px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:10px;margin-top:4px">${Workflow.escape(assessment?.response)}</textarea>
          </label>
          <p class="sub" data-cycle-assessment-status="${id}" role="status" style="margin-top:6px"></p>
          <button class="tool-btn" data-cycle-assess="${id}" style="margin-top:6px">${assessment ? "Reassess with Coach K" : "Assess cycle & transfer with Coach K"}</button>
        </div>`;
    }).join(""));
    workflowCard.querySelectorAll("[data-cycle-assess]").forEach((button) => {
      button.addEventListener("click", async () => {
        const cycle = completedCycles.find((item) => item.id === button.dataset.cycleAssess);
        const cycleCard = button.closest("[data-cycle-card]");
        const scenario = cycleCard.querySelector("[data-cycle-scenario]").value.trim();
        const response = cycleCard.querySelector("[data-cycle-response]").value.trim();
        const status = cycleCard.querySelector("[data-cycle-assessment-status]");
        if (scenario.length < 20 || response.length < 20) {
          status.textContent = "Add a changed-condition scenario and a specific adaptation (at least 20 characters each).";
          return;
        }
        button.disabled = true;
        button.textContent = "Coach K is assessing…";
        status.textContent = "Checking the saved evidence and your response to the changed condition…";
        try {
          const evidence = JSON.stringify(Workflow.assessmentEvidence(cycle, scenario, response));
          if (evidence.length > 3600) throw new Error("The cycle evidence is too large to assess safely.");
          const request = await fetch("/api/tutor", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              messages: [
                { role: "system", content: "Assess the complete saved coaching cycle and the learner's response to a changed-condition situation. Return only JSON with numeric 0-10 scores for application, reasoning, evidence and transfer, plus concise specific feedback. Score evidence only from the saved match events and artifacts. Score transfer from adaptation to the changed condition. Separate observations from interpretation. Do not assign mastery or claim match performance improved." },
                { role: "user", content: `Assess this completed coaching cycle:\n${evidence}` },
              ],
              mode: "cycle-assessor",
            }),
          });
          if (!request.ok) throw new Error(request.status === 429 ? "Coach K is busy right now. Please try again in a minute." : request.status === 422 ? "Coach K could not assess this cycle. Rephrase your scenario and adaptation, then try again." : "Coach K could not assess this cycle right now. Your saved cycle is unchanged. Please try again later.");
          const result = await request.json();
          const parsed = Workflow.parseAssessment(result.reply);
          Workflow.recordAssessment(cycle.id, { ...parsed, scenario, response });
          renderGrowth(container);
        } catch (error) {
          status.textContent = error.message || "Unable to assess this cycle. Please try again.";
          button.disabled = false;
          button.textContent = cycle.assessment ? "Reassess with Coach K" : "Assess cycle & transfer with Coach K";
        }
      });
    });
  }

  const radar = document.getElementById("radar-wrap");
  const paintRadar = () => { radar.innerHTML = radarSVG(Growth.ratings); };
  paintRadar();

  container.querySelectorAll("[data-skill]").forEach(s => s.addEventListener("input", () => {
    Growth.ratings[s.dataset.skill] = +s.value;
    document.getElementById("v-" + s.dataset.skill).textContent = s.value;
    Growth.save(); paintRadar();
  }));

  const list = document.getElementById("log-list");
  const paintLog = () => {
    list.innerHTML = Growth.log.length
      ? Growth.log.slice().reverse().map(l => `
        <div class="log-item"><span>${escapeHtml(l.text)}</span><span class="when">${new Date(l.t).toLocaleDateString([], { month: "short", day: "numeric" })}</span></div>`).join("")
      : `<p class="empty">No sessions logged yet. Add your first one above.</p>`;
  };
  paintLog();
  document.getElementById("log-add").addEventListener("click", () => {
    const inp = document.getElementById("log-input");
    const text = inp.value.trim();
    if (!text) return;
    Growth.log.push({ text, t: Date.now() });
    Growth.save(); inp.value = ""; paintLog();
  });
  document.getElementById("log-input").addEventListener("keydown", (e) => { if (e.key === "Enter") document.getElementById("log-add").click(); });

  // ---- backup & restore: every pitchcraft.* localStorage key ----
  const PITCHCRAFT_KEYS = TREQUO_BACKUP_KEYS;
  document.getElementById("g-export").addEventListener("click", () => {
    const dump = { app: "Trequo", version: 1, exported: Date.now(), data: {} };
    for (const k of PITCHCRAFT_KEYS) {
      const v = localStorage.getItem(k);
      if (v) try { dump.data[k] = JSON.parse(v); } catch { console.warn("Trequo backup: skipping unreadable key " + k); }
    }
    const url = URL.createObjectURL(new Blob([JSON.stringify(dump, null, 2)], { type: "application/json" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = `pitchcraft-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 2000);
  });
  const fileInput = document.getElementById("g-file");
  document.getElementById("g-import").addEventListener("click", () => fileInput.click());
  fileInput.addEventListener("change", () => {
    const f = fileInput.files[0];
    if (!f) return;
    const reader = new FileReader();
    reader.onload = () => {
      try {
        Growth.importDump(JSON.parse(reader.result));
        location.reload();
      } catch {
        alert("That file doesn't look like a Trequo backup.");
      }
    };
    reader.readAsText(f);
  });

  const cloudUrl = document.getElementById("g-cloud-url");
  const cloudToken = document.getElementById("g-cloud-token");
  const cloudStatus = document.getElementById("g-cloud-status");
  const saveCloudConfig = () => {
    localStorage.setItem("pitchcraft.sync.url", cloudUrl.value.trim());
    localStorage.setItem("pitchcraft.sync.token", cloudToken.value);
  };
  const backupData = () => {
    const dump = { app: "Trequo", version: 1, exported: Date.now(), data: {} };
    for (const k of PITCHCRAFT_KEYS) {
      const v = localStorage.getItem(k);
      if (v) try { dump.data[k] = JSON.parse(v); } catch {}
    }
    return dump;
  };
  const cloudHeaders = () => {
    const headers = { "Content-Type": "application/json" };
    if (cloudToken.value.trim()) headers.Authorization = "Bearer " + cloudToken.value.trim();
    return headers;
  };
  document.getElementById("g-cloud-push").addEventListener("click", async () => {
    saveCloudConfig();
    if (!cloudUrl.value.trim()) { cloudStatus.textContent = "Add a cloud sync endpoint first."; return; }
    cloudStatus.textContent = "Pushing…";
    try {
      const res = await fetch(cloudUrl.value.trim(), { method: "POST", headers: cloudHeaders(), body: JSON.stringify(backupData()) });
      if (!res.ok) throw new Error("HTTP " + res.status);
      cloudStatus.textContent = "Cloud backup pushed.";
    } catch (e) {
      cloudStatus.textContent = "Push failed: " + e.message;
    }
  });
  document.getElementById("g-cloud-pull").addEventListener("click", async () => {
    saveCloudConfig();
    if (!cloudUrl.value.trim()) { cloudStatus.textContent = "Add a cloud sync endpoint first."; return; }
    cloudStatus.textContent = "Pulling…";
    try {
      const res = await fetch(cloudUrl.value.trim(), { headers: cloudHeaders() });
      if (!res.ok) throw new Error("HTTP " + res.status);
      try { Growth.importDump(await res.json()); }
      catch (_) { throw new Error("The endpoint returned an invalid Trequo backup."); }
      cloudStatus.textContent = "Cloud backup pulled. Reloading…";
      setTimeout(() => location.reload(), 700);
    } catch (e) {
      cloudStatus.textContent = "Pull failed: " + e.message;
    }
  });
}
