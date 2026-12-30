/* Coach K — AI tutor chat (uses /api/tutor proxy; key stays server-side) */

const TUTOR_KEY = "pitchcraft.tutor.v1";
const TUTOR_INSTALL_KEY = "pitchcraft.tutor.install";
const Tutor = {
  msgs: [],
  mode: "tutor",
  load() {
    try { const d = JSON.parse(localStorage.getItem(TUTOR_KEY)); if (d) { this.msgs = d.msgs || []; this.mode = d.mode || "tutor"; } } catch {}
  },
  save() { localStorage.setItem(TUTOR_KEY, JSON.stringify({ msgs: this.msgs.slice(-40), mode: this.mode })); },
};

/* Per-install identity (audit item 4, 10 Dec 2026): a random install id,
 * minted into a per-install token by /api/token. The token is stateless
 * (see api/install-token.js), lives 90 days, and is stored next to the
 * install id — never a shared token in the page. Minting fails soft: the
 * call proceeds without a token, exactly as before. */
function tutorInstallId() {
  try {
    const saved = JSON.parse(localStorage.getItem(TUTOR_INSTALL_KEY) || "null");
    if (saved && typeof saved.installId === "string" && saved.installId) return saved;
  } catch {}
  const fresh = { installId: (typeof crypto !== "undefined" && crypto.randomUUID ? crypto.randomUUID() : "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, (c) => { const r = Math.random() * 16 | 0; return (c === "x" ? r : (r & 0x3 | 0x8)).toString(16); })) };
  try { localStorage.setItem(TUTOR_INSTALL_KEY, JSON.stringify(fresh)); } catch {}
  return fresh;
}

async function tutorInstallToken() {
  const saved = tutorInstallId();
  if (saved.token && saved.expiresAt && Date.parse(saved.expiresAt) > Date.now() + 60000) return saved.token;
  try {
    const res = await fetch("/api/token", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ installId: saved.installId }),
    });
    if (!res.ok) return "";
    const data = await res.json();
    if (!data || typeof data.token !== "string" || !data.token) return "";
    try { localStorage.setItem(TUTOR_INSTALL_KEY, JSON.stringify({ installId: saved.installId, token: data.token, expiresAt: data.expiresAt })); } catch {}
    return data.token;
  } catch {
    return "";
  }
}

const TUTOR_MODES = [
  { id: "tutor", label: "Tutor", hint: "Socratic teaching, grounded in your curriculum" },
  { id: "analyst", label: "Analyst", hint: "Works from your logged match events and lab notes" },
  { id: "challenger", label: "Challenger", hint: "Argues against your conclusions to test them" },
  { id: "session-designer", label: "Session Designer", hint: "Turns goals into constraints, repetitions and measurements" },
  { id: "scout", label: "Scout", hint: "Separates opponent facts, interpretations and recommendations" },
  { id: "game-model", label: "Game Model", hint: "Checks consistency across every phase of play" },
  { id: "performance-mentor", label: "Performance Mentor", hint: "Reviews preparation, load and controllable behaviours" },
  { id: "reflective-coach", label: "Reflective Coach", hint: "Uses evidence to improve the next coaching decision" },
];

function tutorWelcome() {
  return { role: "assistant", content: "I'm Coach K. I know your lessons and mastery levels. Bring me a solution you wrote, a match moment, or a session plan — I'll challenge it, grade it, and push your thinking. What are we working on?" };
}

function renderTutor(container) {
  Tutor.load();
  if (!Tutor.msgs.length) { Tutor.msgs = [tutorWelcome()]; Tutor.save(); }
  container.innerHTML = `<div class="page" id="tutor-root"></div>`;
  const root = document.getElementById("tutor-root");
  const mastery = (() => {
    try { return Object.keys(JSON.parse(localStorage.getItem("pitchcraft.curr.v1"))?.lessons || {}).length; } catch { return 0; }
  })();

  const render = () => {
    root.innerHTML = `
      <h1>Coach K</h1>
      <p class="sub">Your AI tutor — Socratic, honest, grounded in your curriculum${mastery ? ` (${mastery} lessons attempted)` : ""}.</p>
      <div class="chip-row" style="margin-top:10px" id="t-modes">
        ${TUTOR_MODES.map(m => `<button class="chip ${m.id === Tutor.mode ? "active" : ""}" data-mode="${m.id}" title="${m.hint}">${m.label}</button>`).join("")}
      </div>
      <div class="tutor-thread card" id="t-thread" style="margin-top:12px;max-height:55vh;overflow-y:auto"></div>
      <div class="inline-form" style="margin-top:10px">
        <input type="text" id="t-input" placeholder="Ask, or paste your written solution…"/>
        <button id="t-send">Send</button>
      </div>
      <div class="chip-row" style="margin-top:8px">
        <button class="chip" data-q="Grade my latest written solution out of 10 and tell me what's missing.">Grade my solution</button>
        <button class="chip" data-q="Design me a 90-minute U15 session on defensive transition. Quiz me on why each block is there.">Plan a session</button>
        <button class="chip" data-q="Ask me 3 hard questions about pressing triggers and cover shadows.">Quiz me</button>
        <button class="chip" data-q="I lost this week 3-1. Ask me the questions a mentor coach would ask before giving advice.">Mentor me</button>
      </div>
      <button class="tool-btn danger" id="t-clear" style="margin-top:8px">Clear conversation</button>`;
    root.querySelector("#t-clear").addEventListener("click", () => {
      Tutor.msgs = [tutorWelcome()]; Tutor.save(); render();
    });
    const thread = root.querySelector("#t-thread");
    thread.innerHTML = Tutor.msgs.map(m =>
      `<div class="tmsg ${m.role}">${m.content.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/\n/g, "<br/>")}</div>`).join("");
    thread.scrollTop = thread.scrollHeight;

    const send = async (text) => {
      const inp = root.querySelector("#t-input");
      const content = (text || inp.value).trim();
      if (!content || root.dataset.busy) return;
      inp.value = "";
      root.dataset.busy = "1";
      Tutor.msgs.push({ role: "user", content });
      Tutor.save(); render();
      thread.innerHTML += `<div class="tmsg user">${content.replace(/</g, "&lt;")}</div>`;
      const typing = document.createElement("div");
      typing.className = "tmsg assistant typing";
      typing.textContent = "…";
      thread.appendChild(typing);
      thread.scrollTop = thread.scrollHeight;
      try {
        /* context-aware: mode, profile with evidence, match log and lab notes ground every answer */
        const st = Curriculum.stats();
        const weakest = Curriculum.weakestTrack();
        let matchCtx = "";
        try {
          Match.load();
          if (Match.events.length) {
            const bt = Match.byTeam();
            matchCtx = ` Logged match: ${Match.summary()}. Shots us/them ${bt.us.shot || 0}/${bt.them.shot || 0}.`;
          }
        } catch {}
        const snapshot = {};
        for (const [name, key] of [
          ["lesson progress", "pitchcraft.curr.v1"], ["match", "pitchcraft.match.v1"], ["match notes", "pitchcraft.lab.v1"],
          ["coaching cycle", "pitchcraft.workflow.v1"],
          ["board", "pitchcraft.board.v2"], ["session", "pitchcraft.session.v1"], ["game model", "pitchcraft.model.v1"],
          ["growth", "pitchcraft.growth.v1"], ["notebook", "pitchcraft.notebook.v1"],
        ]) {
          try { snapshot[name] = JSON.parse(localStorage.getItem(key)); } catch {}
        }
        const moduleContext = Object.entries(snapshot).filter(([, value]) => value).map(([name, value]) =>
          ` ${name}: ${JSON.stringify(value).slice(0, 1800)}`).join("");
        const system = `You are Coach K, the user's personal coaching tutor. Mode: ${Tutor.mode}. Their profile: ${st.mastered}/${st.total} lessons mastered, ${st.attempted} attempted, ${st.due} reviews due, ${st.written} written solutions, ${st.graded} graded by you. Weakest track: "${weakest.name}" (avg level ${weakest.avg.toFixed(1)}/3).${matchCtx}\nLinked module context:${moduleContext}\nBe Socratic, honest, grounded in their curriculum and evidence. Separate facts, interpretations and recommendations. Challenge before you advise. Be concise.`;
        const install = tutorInstallId();
        const token = await tutorInstallToken();
        const headers = { "Content-Type": "application/json", "X-Install-Id": install.installId };
        if (token) headers["Authorization"] = "Bearer " + token;
        const res = await fetch("/api/tutor", {
          method: "POST",
          headers,
          body: JSON.stringify({ messages: [{ role: "system", content: system }, ...Tutor.msgs.slice(-13)], mode: Tutor.mode, stream: true }),
        });
        if (!res.ok) {
          /* The proxy answers in plain words per status; keep them, so "no
           * connection" and "the service is down" stay different sentences. */
          if (res.status === 401) throw new Error("Coach K rejected the saved token. Clear the Coach K settings to mint a fresh install token.");
          if (res.status === 429) throw new Error("Too many Coach K requests. Wait a minute and try again.");
          if (res.status === 503) throw new Error("Coach K is not set up or is temporarily unavailable. Your lessons and tools still work.");
          throw new Error("Coach K request failed (HTTP " + res.status + "). Your lessons and tools still work.");
        }
        const contentType = (res.headers.get("content-type") || "").toLowerCase();
        if (contentType.includes("text/event-stream") && res.body && typeof res.body.getReader === "function") {
          /* Streamed reply: deltas fill the typing bubble live, the done
           * event carries the full text. A stream that ends without a done
           * event is a cut-off reply, never a complete one. */
          const reader = res.body.getReader();
          const decoder = new TextDecoder();
          let buffer = "";
          let streamed = "";
          let sawDone = false;
          let streamError = null;
          let reading = true;
          while (reading) {
            const { done, value } = await reader.read();
            if (done) break;
            buffer += decoder.decode(value, { stream: true });
            const lines = buffer.split("\n");
            buffer = lines.pop();
            for (const line of lines) {
              const trimmed = line.trim();
              if (!trimmed.startsWith("data:")) continue;
              const dataText = trimmed.slice(5).trim();
              if (!dataText || dataText === "[DONE]") continue;
              let event;
              try { event = JSON.parse(dataText); } catch { continue; }
              if (typeof event.delta === "string" && event.delta) {
                streamed += event.delta;
                typing.textContent = streamed;
                thread.scrollTop = thread.scrollHeight;
              } else if (event.done === true && typeof event.reply === "string") {
                streamed = event.reply;
                sawDone = true;
              } else if (typeof event.error === "string" && event.error) {
                streamError = event.error === "response_blocked"
                  ? "Coach K can't answer that request. Rephrase it and try again."
                  : "Coach K could not finish a usable answer. Try again.";
                reading = false;
                break;
              }
            }
          }
          if (streamError) {
            Tutor.msgs.push({ role: "assistant", content: (streamed ? streamed + " " : "") + "(" + streamError + ")" });
          } else if (!sawDone) {
            Tutor.msgs.push({ role: "assistant", content: (streamed ? streamed + " " : "") + "(Reply cut off — try again.)" });
          } else {
            Tutor.msgs.push({ role: "assistant", content: streamed });
          }
        } else {
          const data = await res.json();
          Tutor.msgs.push({ role: "assistant", content: data.reply || "Coach K is not available right now (the tutor service is not set up or is unreachable). Your lessons and tools still work." });
        }
      } catch (error) {
        const message = error && error.message ? error.message : "Can't reach Coach K right now — check your connection.";
        Tutor.msgs.push({ role: "assistant", content: message });
      }
      delete root.dataset.busy;
      Tutor.save(); render();
    };
    root.querySelector("#t-send").addEventListener("click", () => send());
    root.querySelector("#t-input").addEventListener("keydown", (e) => { if (e.key === "Enter") send(); });
    root.querySelectorAll("[data-mode]").forEach(c => c.addEventListener("click", () => {
      Tutor.mode = c.dataset.mode;
      root.querySelectorAll("[data-mode]").forEach(x => x.classList.toggle("active", x.dataset.mode === Tutor.mode));
      Tutor.save();
    }));
    root.querySelectorAll("[data-q]").forEach(c => c.addEventListener("click", () => send(c.dataset.q)));
  };
  render();
}
