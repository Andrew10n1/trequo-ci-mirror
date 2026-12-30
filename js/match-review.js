/* Match Review UI (Nov 25 2026, Instinct): facts -> principle -> interpretation -> next training action -> follow-up. */
const mrEsc = (v) => String(v == null ? "" : v).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");

function renderMatchReview(container) {
  Match.load(); GameModel.load(); MatchReviewEngine.load();
  const facts = MatchReviewEngine.facts(Match.events);
  const suggested = MatchReviewEngine.suggest(facts);
  let draft = { problemId: suggested[0] || "unclear", principle: "", interpretation: "", alternative: "", disprove: "", params: {} };
  let view = "new", flags = [], coach = "";
  const root = document.createElement("div");
  root.className = "page mr";
  container.innerHTML = ""; container.appendChild(root);
  const row = (label, a, b) => `<tr><td>${label}</td><td>${a}</td><td>${b}</td></tr>`;
  const T = ["goal", "shot", "chance", "linebreak", "turnover", "recovery", "press", "tackle"];
  const NAMES = { goal: "Goals", shot: "Shots", chance: "Chances", linebreak: "Line breaks", turnover: "Turnovers", recovery: "Recoveries", press: "Press won", tackle: "Tackles" };

  const paint = () => {
    const reviews = MatchReviewEngine.state.reviews;
    root.innerHTML = `
      <h1>Match Review</h1>
      <p class="sub">What happened, what you think it means, what you intended, and what you train next. Facts come only from your logged events.</p>
      <div class="chip-row"><button class="chip ${view === "new" ? "active" : ""}" data-v="new">New review</button><button class="chip ${view === "past" ? "active" : ""}" data-v="past">Past reviews (${reviews.length})</button></div>
      <div id="mr-body"></div>`;
    root.querySelectorAll("[data-v]").forEach(b => b.addEventListener("click", () => { view = b.dataset.v; paint(); }));
    const body = root.querySelector("#mr-body");
    if (view === "new") newHtml(body); else pastHtml(body);
  };

  const newHtml = (body) => {
    if (!facts.n) { body.innerHTML = `<div class="card section"><h2>No events logged</h2><p class="sub">Log events in Match Study first. A review needs observed facts.</p><button class="tool-btn active" id="mr-go-lab">Open Match Study</button></div>`;
      body.querySelector("#mr-go-lab").addEventListener("click", () => App.navigate("match")); return; }
    const prob = MatchReviewEngine.problems.find(p => p.id === draft.problemId);
    const pr = MatchReviewEngine.principles(GameModel.text, draft.problemId);
    body.innerHTML = `
      <div class="card section"><h2>1. What was observed</h2>
        <table class="mr-table"><tr><th></th><th>Us</th><th>Them</th></tr>${T.map(k => row(NAMES[k], facts.us[k], facts.them[k])).join("")}</table>
        <p class="sub">${facts.n} events · 1st half ${facts.half[1].us + facts.half[1].them}, 2nd half ${facts.half[2].us + facts.half[2].them}</p>
        ${facts.caution ? `<p class="mr-warn">${mrEsc(facts.caution)} This is a label, not a block.</p>` : ""}
        <p class="sub">These are counts of what you logged. They say nothing about why.</p></div>
      <div class="card section"><h2>2. Which problem?</h2>
        ${suggested.length ? `<p class="sub">The log is consistent with: ${suggested.map(id => mrEsc(MatchReviewEngine.problems.find(p => p.id === id).label)).join("; ")}. This is a prompt, not a finding.</p>` : ""}
        <div class="dt-opts">${MatchReviewEngine.problems.map(p => `<label class="dt-opt"><input type="radio" name="mr-p" data-p="${p.id}" ${p.id === draft.problemId ? "checked" : ""}/><span>${mrEsc(p.label)}</span></label>`).join("")}</div></div>
      <div class="card section"><h2>3. What did you intend?</h2>
        ${pr.length ? `<p class="sub">From your Game Model, tap one to use it:</p>${pr.map((x, i) => `<button class="chip mr-pick" data-pi="${i}">${mrEsc(x.phase)}: ${mrEsc(x.text.slice(0, 80))}</button>`).join("")}` : `<p class="sub">No related text in your Game Model yet. Write the principle you wanted to see.</p>`}
        <label class="mr-lbl" for="mr-principle">What you intended</label>
        <textarea class="dt-text" id="mr-principle" rows="2" placeholder="The principle you intended…">${mrEsc(draft.principle)}</textarea></div>
      <div class="card section"><h2>4. Your interpretation</h2>
        <label class="mr-lbl" for="mr-int">Your interpretation: what is happening, and why</label>
        <textarea class="dt-text" id="mr-int" rows="3" placeholder="What do you think is happening, and why?">${mrEsc(draft.interpretation)}</textarea>
        <label class="mr-lbl" for="mr-alt">A rival explanation</label>
        <textarea class="dt-text" id="mr-alt" rows="2" placeholder="One alternative explanation…">${mrEsc(draft.alternative)}</textarea>
        <label class="mr-lbl" for="mr-dis">What would show you are wrong</label>
        <textarea class="dt-text" id="mr-dis" rows="2" placeholder="What evidence would show you are wrong?">${mrEsc(draft.disprove)}</textarea>
        ${paramsHtml(prob, MatchReviewEngine.resolveParams(prob, draft.params), "mr-par")}
        ${flags.length ? `<div class="mr-flags" role="alert">${flags.map(f => `<p>• ${mrEsc(f.msg)}</p>`).join("")}</div>` : ""}
        ${(() => { const w = MatchReviewEngine.check({ ...draft, facts }).warnings; return w.length && (draft.interpretation || draft.principle) ? `<div class="mr-warn">${w.map(x => `<p>Note: ${mrEsc(x.msg)}</p>`).join("")}<p>Notes do not stop you. They are prompts.</p></div>` : ""; })()}
        <button class="tool-btn active" id="mr-build">Build next training action</button></div>`;
    body.querySelectorAll("[data-p]").forEach(i => i.addEventListener("change", () => { draft.problemId = i.dataset.p; sync(body); paint(); }));
    body.querySelectorAll(".mr-pick").forEach(b => b.addEventListener("click", () => { sync(body); draft.principle = pr[+b.dataset.pi].text; paint(); }));
    body.querySelector("#mr-build").addEventListener("click", () => {
      sync(body);
      const c = MatchReviewEngine.check({ ...draft, facts });
      flags = c.flags;
      if (!c.ok) { paint(); return; }
      MatchReviewEngine.build({ ...draft, facts });
      flags = []; view = "past"; paint(); window.scrollTo({ top: 0 });
    });
  };
  const paramsHtml = (prob, vals, cls) => (prob.session.params || []).length ? `<p class="sub" style="margin-top:12px"><b>Practice settings</b> (exercise rules you can change, not tactical laws)</p>${prob.session.params.map(d => `<label class="mr-par-row">${mrEsc(d.label)}<input type="number" min="1" max="60" class="${cls}" data-k="${d.id}" value="${vals[d.id]}"/></label>`).join("")}` : "";
  const readParams = (scope) => { const o = {}; scope.querySelectorAll(".mr-par").forEach(i => { o[i.dataset.k] = Number(i.value); }); return o; };
  const sync = (body) => {
    draft.params = readParams(body);
    const g = (id) => { const e = body.querySelector(id); return e ? e.value : ""; };
    draft.principle = g("#mr-principle"); draft.interpretation = g("#mr-int"); draft.alternative = g("#mr-alt"); draft.disprove = g("#mr-dis");
  };

  const pastHtml = (body) => {
    const rs = MatchReviewEngine.state.reviews;
    if (!rs.length) { body.innerHTML = `<div class="card section"><p class="sub">No reviews yet.</p></div>`; return; }
    body.innerHTML = rs.map(r => `
      <div class="card section" data-r="${r.id}"><h2>${mrEsc(r.problem)}</h2>
        <p class="sub">${new Date(r.at).toLocaleDateString()} · ${r.observed.n} events logged</p>
        <p><b>Intended:</b> ${mrEsc(r.principle)}</p>
        <p><b>Interpretation:</b> ${mrEsc(r.interpretation)}</p>
        <p class="sub"><b>Alternative:</b> ${mrEsc(r.alternative)}<br><b>Would disprove:</b> ${mrEsc(r.disprove)}</p>
        ${(r.warnings || []).length ? `<p class="mr-warn">${r.warnings.map(x => mrEsc(x.msg)).join(" ")}</p>` : ""}
        <h2 style="margin-top:14px">Next training: ${mrEsc(r.action.title)}</h2>
        <div class="dt-alt strong"><b>Built from your review</b><br>${[r.action.linked.principle ? "Principle: " + r.action.linked.principle : "", r.action.linked.testA, r.action.linked.testB, r.action.linked.against, r.action.linked.baseline].map(mrEsc).join("<br>")}</div>
        ${r.action.steps.map(s => `<div class="dt-alt"><b>${mrEsc(s.stage)}</b> · ${s.mins} min<br>${mrEsc(s.form)}<br><span class="sub">Coach: ${s.points.map(mrEsc).join("; ")}</span></div>`).join("")}
        ${(() => { const pr = MatchReviewEngine.problems.find(x => x.id === r.problemId); return paramsHtml(pr, r.params || {}, "mr-par") + ((pr.session.params || []).length ? `<button class="tool-btn mr-setpar">Update practice settings</button>` : ""); })()}
        ${(r.action.matched || []).length ? `<p class="sub">For a fair comparison keep matched: ${r.action.matched.map(mrEsc).join(", ")}.</p>` : ""}
        <p class="sub">${mrEsc(r.action.constraint)}<br><b>Measure next time:</b> ${mrEsc(r.action.measure)}</p>
        <p class="sub dt-limits">${mrEsc(r.action.template)}</p>
        ${r.followUp ? `<p class="dt-ok"><b>Follow-up:</b> ${mrEsc(r.followUp.comparison)}<br>${mrEsc(r.followUp.note)}</p>` : `
          <textarea class="dt-text mr-note" rows="2" placeholder="After the next match: what did you see?"></textarea>
          <button class="tool-btn mr-fu">Compare with current Match Study log</button>
          <p class="dt-err mr-fuerr" role="alert"></p>`}
        <div class="mr-handoff"><p class="sub"><b>Session Designer</b>: send this review as an editable draft. The steps are text outlines, not verified game forms.</p>
          <label class="mr-par-row">Age band (optional)<input type="text" class="mr-band" maxlength="40" placeholder="e.g. U15"/></label>
          <label class="mr-par-row">Squad size (optional)<input type="number" class="mr-squad" min="1" max="60"/></label>
          <p class="dt-err mr-ho-msg" role="alert"></p>
          <button class="tool-btn mr-send">Send to Session Designer</button></div>
        <button class="tool-btn mr-ask">Ask Coach K to challenge this</button>
        <div class="tmsg assistant dt-coach" hidden></div>
      </div>`).join("");
    body.querySelectorAll("[data-r]").forEach(card => {
      const r = rs.find(x => x.id === card.dataset.r);
      card.querySelector(".mr-send").addEventListener("click", () => {
        const msg = card.querySelector(".mr-ho-msg");
        try {
          const draft = MatchReviewEngine.toSessionDraft(MatchReviewEngine.state.reviews.find(x => x.id === r.id), { band: card.querySelector(".mr-band").value, squad: card.querySelector(".mr-squad").value });
          if (typeof SessionDesign !== "undefined" && typeof SessionDesign.importDraft === "function") {
            SessionDesign.importDraft(draft);
            App.navigate("design");
          } else {
            localStorage.setItem("pitchcraft.sessiondesign.import.v1", JSON.stringify(draft));
            msg.style.color = "var(--lime)";
            msg.textContent = "Draft saved for the Session Designer. It opens there when that tool is available in this build.";
          }
        } catch (e) { msg.style.color = ""; msg.textContent = e.message; }
      });
      const sp = card.querySelector(".mr-setpar");
      if (sp) sp.addEventListener("click", () => { MatchReviewEngine.setParams(r.id, readParams(card)); paint(); });
      const fu = card.querySelector(".mr-fu");
      if (fu) fu.addEventListener("click", () => {
        try { MatchReviewEngine.followUp(r.id, facts, card.querySelector(".mr-note").value); paint(); }
        catch (e) { card.querySelector(".mr-fuerr").textContent = e.message; }
      });
      card.querySelector(".mr-ask").addEventListener("click", async () => {
        const box = card.querySelector(".dt-coach"); box.hidden = false; box.textContent = "…";
        try {
          const res = await fetch("/api/tutor", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ messages: [{ role: "user", content: MatchReviewEngine.coachSummary(r) }], mode: "challenger" }) });
          box.innerHTML = mrEsc((await res.json()).reply || "Coach K is unavailable right now.").replace(/\n/g, "<br>");
        } catch { box.textContent = "Can't reach Coach K right now."; }
      });
    });
  };
  paint();
}
