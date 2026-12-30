/* UI-only helpers: fold long intros, step through quiz questions. */
/* Pure helpers (unit-tested in tests/compact.test.js). */
const PcCompact = {
  /* accessible name for a control that has none: title, placeholder, skill rating, or its id */
  controlLabel(c) {
    if (c.title) return c.title;
    if (c.placeholder) return c.placeholder;
    if (c.skill) return c.skill.charAt(0).toUpperCase() + c.skill.slice(1) + " rating";
    if (c.id) return c.id.replace(/^[a-z]-/, "").replace(/[-_]+/g, " ");
    return "";
  },
  /* stable CSS selector for an element that may be redrawn: id first, then its first data-* attribute */
  stableSelector(c) {
    const q = v => String(v).replace(/["\\]/g, "\\$&");
    if (c.id) return '[id="' + q(c.id) + '"]';
    const keys = Object.keys(c.data || {});
    if (keys.length) {
      const k = keys[0].replace(/[A-Z]/g, m => "-" + m.toLowerCase());
      return "[data-" + k + '="' + q(c.data[keys[0]]) + '"]';
    }
    return "";
  },
  /* focus trap: index of the next focusable item inside a dialog, wrapping at both ends */
  nextFocusIndex(count, current, backwards) {
    if (count <= 0) return -1;
    if (current < 0 || current >= count) return backwards ? count - 1 : 0;
    return backwards ? (current - 1 + count) % count : (current + 1) % count;
  },
};
if (typeof module !== "undefined" && module.exports) module.exports = PcCompact;

(function () {
  if (typeof window === "undefined" || typeof window.matchMedia !== "function" || typeof MutationObserver === "undefined") return;
  const mql = window.matchMedia("(max-width: 640px)");

  function foldIntros(root) {
    if (!mql.matches) return;
    root.querySelectorAll("#app .page .sub:not([data-pcf])").forEach(p => {
      if (p.closest(".card, .hero, details, [data-qi]")) return;
      p.dataset.pcf = "1";
      if ((p.textContent || "").length < 110) return;
      p.classList.add("pc-fold");
      const b = document.createElement("button");
      b.type = "button"; b.className = "pc-more"; b.textContent = "More";
      b.setAttribute("aria-expanded", "false");
      b.addEventListener("click", () => {
        const open = p.classList.toggle("pc-fold") === false;
        b.textContent = open ? "Less" : "More";
        b.setAttribute("aria-expanded", String(open));
      });
      p.after(b);
    });
  }

  function stepQuiz(card) {
    const qs = [...card.querySelectorAll(":scope > [data-qi]")];
    if (qs.length < 2 || card.dataset.pcq) return;
    card.dataset.pcq = "1";
    const first = qs[0];
    const head = document.createElement("div");
    head.className = "pc-qhead";
    head.innerHTML = '<div class="pc-qbar"><i></i></div><span class="pc-qcount"></span>';
    first.before(head);
    const nav = document.createElement("div");
    nav.className = "pc-qnav";
    nav.innerHTML = '<button type="button" class="tool-btn pc-prev">← Back</button><button type="button" class="tool-btn pc-next">Next →</button>';
    qs[qs.length - 1].after(nav);
    const prev = nav.querySelector(".pc-prev"), next = nav.querySelector(".pc-next");
    const result = card.querySelector("#l-result");
    let i = 0;
    const show = () => {
      qs.forEach((q, k) => { q.hidden = k !== i; });
      head.querySelector("i").style.width = ((i + 1) / qs.length * 100) + "%";
      head.querySelector(".pc-qcount").textContent = "Question " + (i + 1) + " of " + qs.length;
      prev.disabled = i === 0;
      const done = !!qs[i].dataset.done;
      const last = i === qs.length - 1;
      next.hidden = last;
      next.disabled = !done;
      if (result) result.hidden = !(last && done) && !result.children.length ? true : !last;
    };
    prev.addEventListener("click", () => { if (i > 0) { i--; show(); card.scrollTop = 0; } });
    next.addEventListener("click", () => { if (i < qs.length - 1 && qs[i].dataset.done) { i++; show(); card.scrollTop = 0; } });
    // answer clicks set data-done in the original handler; refresh after it ran
    qs.forEach(q => q.addEventListener("click", () => setTimeout(() => {
      show();
      // after the final answer the summary card is in view
      if (i === qs.length - 1 && q.dataset.done && result) result.scrollIntoView({ block: "nearest", behavior: "smooth" });
    }, 0)));
    show();
  }


  function compactTracks(root) {
    root.querySelectorAll(".track-card:not([data-pct])").forEach(c => {
      c.dataset.pct = "1";
      const ps = [...c.querySelectorAll(":scope > p")];
      if (!ps.length) return;
      const d = document.createElement("details");
      d.className = "crit pc-about";
      d.innerHTML = "<summary>About this track</summary>";
      ps[0].before(d);
      ps.forEach(p => d.appendChild(p));
    });
    root.querySelectorAll("#personal-plan:not([data-pct])").forEach(c => {
      const items = c.querySelectorAll("[data-plan-lesson]");
      if (!items.length) return;
      c.dataset.pct = "1";
      if (items.length <= 2) return;
      const d = document.createElement("details");
      d.className = "crit pc-about";
      d.innerHTML = "<summary>" + (items.length - 2) + " more suggested lessons</summary>";
      items[2].before(d);
      [...items].slice(2).forEach(b => d.appendChild(b));
    });
  }


  /* give unlabeled form controls an accessible name */
  function nameControls(root) {
    root.querySelectorAll("#app input:not([aria-label]):not([type=hidden]), #app select:not([aria-label]), #app textarea:not([aria-label])").forEach(el => {
      if (el.labels && el.labels.length) return;
      if (el.closest("label")) return;
      const label = PcCompact.controlLabel({ title: el.getAttribute("title"), placeholder: el.placeholder, skill: el.dataset.skill, id: el.id });
      if (label) el.setAttribute("aria-label", label);
    });
  }


  /* dialog behaviour for the shared lesson/drill modal: name, focus in, trap, Escape, focus back */
  let opener = null, openerSel = "", modalWasOpen = false;
  function focusables(modal) {
    return [...modal.querySelectorAll("button, a[href], input:not([type=hidden]), select, textarea, summary, [tabindex]:not([tabindex='-1'])")]
      .filter(e => !e.disabled && e.getClientRects().length > 0);
  }
  function watchModal() {
    const modal = document.getElementById("modal");
    if (!modal) return;
    const open = !modal.hidden;
    if (open && !modalWasOpen) {
      modalWasOpen = true;
      modal.setAttribute("role", "dialog");
      modal.setAttribute("aria-modal", "true");
      const heading = modal.querySelector("h1, h2");
      if (heading) { heading.id = heading.id || "modal-title"; modal.setAttribute("aria-labelledby", heading.id); }
      const close = modal.querySelector("#modal-close, .close-btn");
      if (close && !close.getAttribute("aria-label")) close.setAttribute("aria-label", "Close");
      const card = document.getElementById("modal-card");
      if (card) { card.tabIndex = -1; card.focus({ preventScroll: true }); }
    } else if (!open && modalWasOpen) {
      modalWasOpen = false;
      restoreFocus();
    }
  }
  function rememberOpener(el) {
    const modal = document.getElementById("modal");
    if (!el || !modal || !modal.hidden || modal.contains(el)) return;
    opener = el;
    openerSel = PcCompact.stableSelector({ id: el.id, data: Object.assign({}, el.dataset) });
  }
  document.addEventListener("focusin", e => rememberOpener(e.target));
  /* Safari does not focus buttons on click, so also remember the clicked control */
  document.addEventListener("click", e => rememberOpener(e.target.closest && e.target.closest("button, a[href], [tabindex]")), true);
  /* focus goes back to the opener, or to its redrawn twin, or to the page heading; never to <body> */
  function restoreFocus() {
    let target = opener && document.contains(opener) ? opener : null;
    if (!target && openerSel) target = document.querySelector("#app " + openerSel);
    if (!target) {
      target = document.querySelector("#app h1");
      if (target) target.tabIndex = -1;
    }
    if (target) target.focus({ preventScroll: true });
  }
  document.addEventListener("keydown", e => {
    const modal = document.getElementById("modal");
    if (!modal || modal.hidden) return;
    if (e.key === "Escape") {
      const close = modal.querySelector("#modal-close, .close-btn");
      if (close) { e.preventDefault(); close.click(); }
      return;
    }
    if (e.key !== "Tab") return;
    const items = focusables(modal);
    const i = PcCompact.nextFocusIndex(items.length, items.indexOf(document.activeElement), e.shiftKey);
    if (i >= 0) { e.preventDefault(); items[i].focus(); }
  });

  function scan() {
    watchModal();
    nameControls(document);
    compactTracks(document);
    document.querySelectorAll(".hero > svg.pitch:not([data-pcs])").forEach(v => { v.dataset.pcs = "1"; v.setAttribute("preserveAspectRatio", "xMidYMid slice"); });
    foldIntros(document);
    const mc = document.getElementById("modal-card");
    if (mc) {
      const holder = mc.querySelector("[data-qi]");
      if (holder && holder.parentElement) stepQuiz(holder.parentElement);
    }
  }
  let t = 0;
  new MutationObserver(() => { cancelAnimationFrame(t); t = requestAnimationFrame(scan); })
    .observe(document.body, { childList: true, subtree: true });
  window.addEventListener("DOMContentLoaded", scan);
  const modalEl = document.getElementById("modal");
  if (modalEl) new MutationObserver(watchModal).observe(modalEl, { attributes: true, attributeFilter: ["hidden"] });
})();
