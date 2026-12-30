/* Match Analysis Lab — six observation modes (spec §8).
   Live logging stays in match.js; the lab wraps it with guided modes. */

const LAB_KEY = "pitchcraft.lab.v1";
const Lab = {
  notes: {},
  load() { try { this.notes = JSON.parse(localStorage.getItem(LAB_KEY)) || {}; } catch { this.notes = {}; } },
  save() { localStorage.setItem(LAB_KEY, JSON.stringify(this.notes)); },
};

const LAB_MODES = [
  { id: "log", label: "Live logging", icon: "🎯", desc: "Tap the pitch to log events, heatmap and stats." },
  { id: "watch", label: "Watch & Understand", icon: "👁", desc: "Watch with one question. Observe before you judge." },
  { id: "guided", label: "Guided Analysis", icon: "🧭", desc: "Six prompts take you from facts to solutions." },
  { id: "challenge", label: "Tactical Challenge", icon: "⚔️", desc: "Scenario, your solution, then expert evaluation." },
  { id: "breakdown", label: "Match Breakdown", icon: "📋", desc: "Full-report framework for one match." },
  { id: "scout", label: "Opposition Scouting", icon: "🕵️", desc: "Build a scouting assignment, get a report." },
  { id: "report", label: "Match Report", icon: "📄", desc: "Compile everything into an exportable analyst report." },
  { id: "self", label: "Self-Analysis", icon: "🪞", desc: "Reflect on your own team or session." },
];

/* Guided analysis prompts (facts → interpretation → solution) */
const GUIDED_PROMPTS = [
  ["Structures", "What shapes do both teams use in and out of possession? (Describe, don't judge.)"],
  ["Objectives", "What is each team trying to achieve with the ball — where do they want to create chances?"],
  ["Space & time", "Where did space open up, and what caused it? (A run, a shift, a turnover?)"],
  ["Key moments", "Which 2-3 moments decided the match? Replay them in your head."],
  ["Opponent intention", "What was the opponent's plan? How did they try to hurt the other team?"],
  ["Solutions", "If you coached either team: what would you change first, and with which exercise?"],
];

/* Tactical challenge scenarios: situation → user solution → evaluation guide */
const CHALLENGES = [
  { id: "ch1", title: "The bypassed press",
    situation: "You press high with your forwards. The opponent's six drops between the centre-backs and every pass over your first line releases their 8 into the pocket. You're chasing shadows — but your players ARE running.",
    evaluate: ["Was your diagnosis structural (chain doesn't shift, lane into the pocket uncovered) rather than 'they need to run more'?",
      "Did you fix the first line (striker curves run to block the drop pass) or the second line (pivots mark the pocket)?",
      "Did you plan the failed case — rest defence for when the bypass comes?",
      "Strong answers retrain it with a conditioned game, e.g. pressing starts only on the drop-pass trigger (Seeger 1.5.5)."] },
  { id: "ch2", title: "Low block, no space",
    situation: "You dominate the ball 70%, opponent defends a 5-3-2 deep block. Your team recycles endlessly between the centre-backs. Chances: one deflected shot. The crowd is frustrated; your captain wants you to 'just cross more'.",
    evaluate: ["Did you name the real problem — no qualitative or dynamic superiority against a settled block, not lack of crosses?",
      "Did you propose creating gaps: overloads on one side, third-man combinations, a deep-lying runner between the lines, second-ball structure for recycle-and-switch?",
      "Did you address patience and game states (a 0-0 block is also an achievement for them)?",
      "Weak answers add crosses into a packed box — more of what already fails." ] },
  { id: "ch3", title: "The counter-attack trade",
    situation: "Your team scores a lot — but has also conceded 8 goals in 5 matches from their own attacking corners and high losses. Your striker wants freedom to roam; your centre-backs are slow.",
    evaluate: ["Did you separate the two leaks: set-piece rest defence and open-play counterpressing?",
      "Did you design rest defence (e.g. 3 behind the ball, one holding midfielder always at halfway) instead of 'everyone get back'?",
      "Did you connect the striker's role to the loss moments (first defender on a lost ball, or first presser on the keeper)?",
      "Strong answers accept trade-offs consciously: how much risk is the game state worth?" ] },
];

function renderLab(container) {
  Lab.load();
  let mode = "log";
  container.innerHTML = `<div class="page" id="lab-root"></div>`;
  const root = document.getElementById("lab-root");

  const noteField = (id, label, ph) => {
    const val = Lab.notes[id] || "";
    return `<label style="display:block;margin-top:10px"><span style="font-size:13px;color:var(--muted);font-weight:600">${label}</span>
      <textarea data-note="${id}" style="width:100%;min-height:64px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:10px 12px;font-size:13.5px;line-height:1.5;margin-top:4px" placeholder="${ph}">${val}</textarea></label>`;
  };
  root.querySelectorAll("textarea[data-note]").forEach(t => t.addEventListener("change", () => {
    Lab.notes[t.dataset.note] = t.value.trim(); Lab.save();
  }));

  const render = () => {
    root.innerHTML = `
      <h1>Match Study</h1>
      <p class="sub">Six ways to analyse one match — from watching to reporting.</p>
      <div class="chip-row" style="margin-top:12px">
        ${LAB_MODES.map(m => `<button class="chip ${m.id === mode ? "active" : ""}" data-mode="${m.id}">${m.icon} ${m.label}</button>`).join("")}
      </div>
      <div id="lab-body" style="margin-top:12px"></div>`;
    root.querySelectorAll(".chip[data-mode]").forEach(c => c.addEventListener("click", () => { mode = c.dataset.mode; render(); }));

    const body = document.getElementById("lab-body");

    if (mode === "log") {
      const wrap = document.createElement("div");
      body.appendChild(wrap);
      renderMatch(wrap);
      return;
    }

    if (mode === "watch") {
      body.innerHTML = `
        <div class="card">
          <h2>Watch & Understand</h2>
          <p class="sub">Watch any match (live or video) with ONE question. Facts first, judgement later — the analyst's discipline.</p>
          ${noteField("watch-q", "Your focus question", "e.g. How does the team in possession escape the high press?")}
          ${noteField("watch-facts", "Facts only — what did you SEE?", "Moments, movements, scores. No opinions.")}
          <details class="crit" style="margin-top:10px"><summary>Why facts first?</summary>
            <p>Interpretation too early filters your perception: you see what you expect. Professional analysis separates observation (the ball went to the fullback, the line stepped up) from evaluation (that was bad). Log facts here; interpret in Guided Analysis.</p></details>
        </div>`;
    }

    if (mode === "guided") {
      body.innerHTML = `
        <div class="card">
          <h2>Guided Analysis</h2>
          <p class="sub">Six prompts: from raw facts to a coaching solution.</p>
          ${GUIDED_PROMPTS.map(([h, q], i) => noteField("guided-" + i, (i + 1) + ". " + h, q)).join("")}
        </div>`;
    }

    if (mode === "challenge") {
      body.innerHTML = `
        <p class="sub" style="margin-bottom:10px">Three real coaching dilemmas. Write your solution — then compare with the expert guide.</p>
        ${CHALLENGES.map(c => `
          <div class="card" style="margin-bottom:12px">
            <h2>⚔️ ${c.title}</h2>
            <p style="font-size:14px;line-height:1.5;margin-top:6px">${c.situation}</p>
            ${noteField("challenge-" + c.id, "Your solution", "Diagnose, decide, train. What do you do?")}
            <details class="crit"><summary>Expert evaluation guide</summary>
              <ul class="points" style="margin-top:4px">${c.evaluate.map(e => `<li>${e}</li>`).join("")}</ul>
            </details>
          </div>`).join("")}`;
    }

    if (mode === "breakdown") {
      body.innerHTML = `
        <div class="card">
          <h2>Match Breakdown</h2>
          <p class="sub">The full report, one match: phases, principles, moments, verdict.</p>
          ${noteField("bd-match", "Match & context", "Teams, competition, what was at stake")}
          ${noteField("bd-shapes", "Structures per phase", "Shapes in possession, out of possession, both transitions")}
          ${noteField("bd-goals", "How the goals happened", "Every goal: phase, principle won/lost, key action")}
          ${noteField("bd-moments", "Three key moments", "The moments that changed the match")}
          ${noteField("bd-verdict", "Verdict & coaching takeaways", "What would you take into your own training?")}
        </div>`;
    }

    if (mode === "scout") {
      body.innerHTML = `
        <div class="card">
          <h2>Opposition Scouting</h2>
          <p class="sub">Fill in what they do — the report builds itself below.</p>
          ${noteField("sc-shape", "Shape & pressing", "Formation, in/out of possession; high, mid or low block; pressing triggers")}
          ${noteField("sc-build", "Build-up & attack", "How they play out; where chances come from; set-pieces")}
          ${noteField("sc-weak", "Weaknesses & how to exploit", "What beats them? Be specific: which lane, which zone, which moment")}
        </div>
        <div class="card section" id="scout-report" style="border-color:var(--green)">
          <h2>Auto-report</h2>
          <p id="scout-text" style="font-size:13.5px;line-height:1.6;margin-top:8px;color:var(--muted)"></p>
          <button class="tool-btn" id="scout-copy" style="margin-top:10px">📋 Copy report</button>
        </div>`;
      const build = () => {
        const g = (k) => Lab.notes[k] || "—";
        document.getElementById("scout-text").textContent =
          `OPPOSITION REPORT — Shape: ${g("sc-shape")} Build-up & attack: ${g("sc-build")} How we hurt them: ${g("sc-weak")}`;
      };
      root.querySelectorAll("textarea[data-note^=sc-]").forEach(t => t.addEventListener("input", build));
      document.getElementById("scout-copy").addEventListener("click", () => {
        navigator.clipboard && navigator.clipboard.writeText(document.getElementById("scout-text").textContent);
      });
      build();
    }

    if (mode === "report") {
      /* professional workflow: merge logged events + every written analysis into one exportable report */
      try { Match.load(); } catch {}
      const g = (k, d) => Lab.notes[k] || d || "—";
      const counts = {};
      for (const e of Match.events) counts[e.type] = (counts[e.type] || 0) + 1;
      const evLine = Match.events.length
        ? Object.entries(counts).map(([t, n]) => `${n}× ${t}`).join(" · ") + ` (${Match.events.length} events logged)`
        : "no events logged yet";
      const sect = (h, v) => {
        const lines = String(v || "").split("\n").map(s => s.trim()).filter(s => s && !s.endsWith(": —") && !/^[A-Za-z &]+:\s*$/.test(s));
        return lines.length ? `<h3 style="margin:10px 0 2px;font-size:14px">${h}</h3><p style="font-size:13.5px;line-height:1.55;white-space:pre-wrap">${lines.join("\n")}</p>` : "";
      };
      body.innerHTML = `
        <div class="card section" id="lab-report">
          <h2>Match Report</h2>
          <p class="sub">Compiled from your live log and every analysis you've written. Export it as PDF.</p>
          <h3 style="margin:10px 0 2px;font-size:14px">Live data</h3>
          <p style="font-size:13.5px">${evLine}</p>
          ${sect("Watch & understand", g("watch-q") !== "—" ? `Q: ${g("watch-q")}\nFacts: ${g("watch-facts")}` : "")}
          ${sect("Guided analysis", (["Structures","Objectives","Space & time","Key moments","Opponent intention","Solutions"].map((h, i) => Lab.notes["guided-" + i] ? `${h}: ${Lab.notes["guided-" + i]}` : "").filter(Boolean).join("\n")) || "")}
          ${sect("Breakdown", `Match: ${g("bd-match")}\nShapes: ${g("bd-shapes")}\nGoals: ${g("bd-goals")}\nKey moments: ${g("bd-moments")}\nVerdict: ${g("bd-verdict")}`)}
          ${sect("Opposition scouting", `Shape & pressing: ${g("sc-shape")}\nBuild-up & attack: ${g("sc-build")}\nHow to exploit: ${g("sc-weak")}`)}
          ${sect("Self-analysis", `Goal: ${g("self-goal")}\nWorked: ${g("self-worked")}\nFlop: ${g("self-flopped")}\nNext: ${g("self-next")}`)}
          <button class="tool-btn" id="lab-pdf" style="margin-top:12px;width:100%">📄 Export report as PDF</button>
        </div>`;
      document.getElementById("lab-pdf").addEventListener("click", () => App.exportPDF("Match analysis report", document.getElementById("lab-report")));
      if (!Object.keys(Lab.notes).length && !Match.events.length) {
        body.innerHTML += `<p class="empty" style="margin-top:10px">Nothing to report yet — start with Live logging or Watch & Understand.</p>`;
      }
    }

    if (mode === "self") {
      body.innerHTML = `
        <div class="card">
          <h2>Self-Analysis</h2>
          <p class="sub">Your team, your session, your decisions — honest reflection drives growth.</p>
          ${noteField("self-goal", "What did I want to achieve?", "The one behaviour this session targeted")}
          ${noteField("self-worked", "What worked — and what shows it?", "Evidence, not feelings")}
          ${noteField("self-flopped", "What didn't work — and why really?", "Design? Timing? Coaching behaviour?")}
          ${noteField("self-next", "One change for next session", "One parameter, one rule, one focus")}
        </div>`;
    }

    body.querySelectorAll("textarea[data-note]").forEach(t => t.addEventListener("change", () => {
      Lab.notes[t.dataset.note] = t.value.trim(); Lab.save();
    }));
  };
  render();
}
