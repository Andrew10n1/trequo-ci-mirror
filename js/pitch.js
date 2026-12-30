/* Pitch drawing helpers + animation engine (shared) */
const PITCH = { w: 100, h: 64 }; // full pitch, landscape

function pitchSVG(id, { half = false, view = null } = {}) {
  const w = half ? PITCH.w / 2 + 0 : PITCH.w;
  const vb = half ? { w: 50, h: PITCH.h, x: 50 } : { w: PITCH.w, h: PITCH.h, x: 0 };
  const crop = view ? { x: view.x, y: view.y, w: view.w, h: view.h } : { x: vb.x, y: 0, w: vb.w, h: PITCH.h };
  const cx = vb.x + vb.w / 2;
  const stripes = [];
  const n = 10, sw = vb.w / n;
  for (let i = 0; i < n; i++) {
    if (i % 2 === 0) stripes.push(`<rect x="${(vb.x + i * sw).toFixed(2)}" y="0" width="${sw.toFixed(2)}" height="${PITCH.h}" fill="rgba(255,255,255,0.025)"/>`);
  }
  return `<svg class="pitch" viewBox="${crop.x} ${crop.y} ${crop.w} ${crop.h}" id="${id}" preserveAspectRatio="xMidYMid meet">
    <defs>
      <radialGradient id="grass-${id}" cx="50%" cy="40%" r="80%">
        <stop offset="0%" stop-color="#155e3a"/><stop offset="100%" stop-color="#0a2e1d"/>
      </radialGradient>
    </defs>
    <rect x="${vb.x}" y="0" width="${vb.w}" height="${PITCH.h}" fill="url(#grass-${id})"/>
    ${stripes.join("")}
    <g stroke="rgba(255,255,255,0.5)" stroke-width="0.45" fill="none">
      <rect x="${vb.x + 1}" y="1" width="${vb.w - 2}" height="${PITCH.h - 2}"/>
      ${half ? `<path d="M ${vb.x + vb.w - 1} 1 v 62" />` : `<path d="M ${cx} 1 v 62"/>`}
      ${half
        ? `<circle cx="${cx}" cy="32" r="7.5"/><circle cx="${cx}" cy="32" r="0.6" fill="rgba(255,255,255,0.5)"/>`
        : `<circle cx="${cx}" cy="32" r="7.5"/><circle cx="${cx}" cy="32" r="0.6" fill="rgba(255,255,255,0.5)"/>`}
      ${half
        ? `<rect x="${vb.x + 1}" y="14" width="16.5" height="36"/><rect x="${vb.x + 1}" y="24" width="5.5" height="16"/><path d="M ${vb.x + 17.5} 24 A 7.5 7.5 0 0 0 ${vb.x + 17.5} 40"/>`
        : `<rect x="${vb.x + 1}" y="14" width="16.5" height="36"/><rect x="${vb.x + 1}" y="24" width="5.5" height="16"/>
           <rect x="${vb.x + vb.w - 17.5}" y="14" width="16.5" height="36"/><rect x="${vb.x + vb.w - 6.5}" y="24" width="5.5" height="16"/>
           <path d="M ${vb.x + 17.5} 24 A 7.5 7.5 0 0 0 ${vb.x + 17.5} 40"/>
           <path d="M ${vb.x + vb.w - 17.5} 24 A 7.5 7.5 0 0 1 ${vb.x + vb.w - 17.5} 40"/>`}
    </g>
  </svg>`;
}

/* ---- Animation engine ----
   anim = { duration: seconds, entities: [ { id, type:'player'|'ball'|'cone', team:'us'|'them', num, path: [[x,y],...], times:[0..1 fractions] } ] }
   Smoothstep interpolates between keyframes. Renders into a container, loops. */
const Anim = {
  instances: [],
  render(container, anim, { interactive = false } = {}) {
    container.innerHTML = pitchSVG("anim-" + Math.random().toString(36).slice(2, 7), anim.view ? { view: anim.view } : {});
    const svg = container.querySelector("svg");
    const nodes = {};
    const trails = {};
    for (const e of anim.entities) {
      if (e.type === "cone") {
        const c = document.createElementNS("http://www.w3.org/2000/svg", "path");
        c.setAttribute("d", "M0,0 L2.2,3.6 L-2.2,3.6 Z");
        c.setAttribute("fill", e.color || "#ff8a3d");
        c.setAttribute("transform", `translate(${e.path[0][0]},${e.path[0][1]})`);
        c.setAttribute("opacity", "0.9");
        svg.appendChild(c);
        continue;
      }
      if (e.type === "zone") {
        const z = document.createElementNS("http://www.w3.org/2000/svg", "rect");
        z.setAttribute("x", e.rect[0]);
        z.setAttribute("y", e.rect[1]);
        z.setAttribute("width", e.rect[2]);
        z.setAttribute("height", e.rect[3]);
        z.setAttribute("fill", e.color ? e.color + "1c" : "rgba(255,255,255,0.045)");
        z.setAttribute("stroke", e.color || "rgba(255,255,255,0.4)");
        z.setAttribute("stroke-width", "0.35");
        z.setAttribute("stroke-dasharray", "1.8 1.4");
        svg.appendChild(z);
        continue;
      }
      if (e.type === "label") {
        const [lx, ly] = e.at;
        const w = Math.max(10, e.text.length * 1.9 + 3);
        const lg = document.createElementNS("http://www.w3.org/2000/svg", "g");
        lg.innerHTML = `<rect x="${lx - w / 2}" y="${ly - 2.6}" width="${w}" height="5.2" rx="2.4" fill="rgba(11,16,26,0.88)" stroke="#ffd166" stroke-width="0.35"/><text x="${lx}" y="${ly + 1.2}" text-anchor="middle" font-size="3.2" font-weight="700" fill="#ffd166"></text>`;
        lg.querySelector("text").textContent = e.text;
        svg.appendChild(lg);
        continue;
      }
      if (e.type === "ring") {
        const [cx, cy, r] = e.ring;
        const rg = document.createElementNS("http://www.w3.org/2000/svg", "circle");
        rg.setAttribute("cx", cx); rg.setAttribute("cy", cy); rg.setAttribute("r", r);
        rg.setAttribute("fill", "rgba(255,138,61,0.07)");
        rg.setAttribute("stroke", "#ff8a3d");
        rg.setAttribute("stroke-width", "0.5");
        svg.appendChild(rg);
        continue;
      }
      if (e.type === "label") continue;
      if (e.type === "arc") {
        const [cx, cy, r, dir] = e.arc;
        const sweep = dir === "right" ? 1 : 0;
        const a = document.createElementNS("http://www.w3.org/2000/svg", "path");
        a.setAttribute("d", `M ${cx},${cy - r} A ${r} ${r} 0 0 ${sweep} ${cx},${cy + r}`);
        a.setAttribute("fill", "rgba(255,255,255,0.045)");
        a.setAttribute("stroke", "rgba(255,255,255,0.55)");
        a.setAttribute("stroke-width", "0.4");
        a.setAttribute("stroke-dasharray", "1.8 1.4");
        a.setAttribute("stroke-linecap", "round");
        svg.appendChild(a);
        continue;
      }
      const isBall = e.type === "ball";
      const trail = document.createElementNS("http://www.w3.org/2000/svg", "path");
      trail.setAttribute("fill", "none");
      trail.setAttribute("stroke", isBall ? "rgba(255,255,255,0.6)" : "rgba(255,255,255,0.3)");
      trail.setAttribute("stroke-width", isBall ? "0.6" : "0.45");
      trail.setAttribute("stroke-dasharray", "2 2");
      trail.setAttribute("d", "M" + e.path.map(p => p.join(",")).join(" L"));
      if (e.path.length >= 2) {
        const markId = "arr-" + (isBall ? "b" : "r") + "-" + Math.random().toString(36).slice(2, 6);
        let defs = svg.querySelector("defs");
        if (!defs) { defs = document.createElementNS("http://www.w3.org/2000/svg", "defs"); svg.prepend(defs); }
        const mk = document.createElementNS("http://www.w3.org/2000/svg", "marker");
        mk.setAttribute("id", markId);
        mk.setAttribute("viewBox", "0 0 10 10");
        mk.setAttribute("refX", "8");
        mk.setAttribute("refY", "5");
        mk.setAttribute("markerWidth", isBall ? "5" : "4");
        mk.setAttribute("markerHeight", isBall ? "5" : "4");
        mk.setAttribute("orient", "auto-start-reverse");
        mk.innerHTML = `<path d="M 0 1.5 L 9 5 L 0 8.5 z" fill="${isBall ? "rgba(255,255,255,0.85)" : "rgba(255,255,255,0.45)"}"/>`;
        defs.appendChild(mk);
        trail.setAttribute("marker-end", `url(#${markId})`);
      }
      svg.appendChild(trail);
      trails[e.id] = trail;

      if (e.type !== "ball" && e.path.length >= 2) {
        const first = e.path[0], last = e.path[e.path.length - 1];
        if (first[0] !== last[0] || first[1] !== last[1]) {
          const ghost = document.createElementNS("http://www.w3.org/2000/svg", "g");
          const gfill = e.team === "them" ? "#ff5470" : "#2fe37a";
          ghost.setAttribute("transform", `translate(${first[0]},${first[1]})`);
          ghost.innerHTML = `<circle r="2.4" fill="${gfill}" fill-opacity="0.18" stroke="${gfill}" stroke-opacity="0.5" stroke-width="0.3" stroke-dasharray="0.9 0.7"/>
            <text y="0.95" text-anchor="middle" font-size="2.6" font-weight="700" fill="rgba(255,255,255,0.55)">${e.num || ""}</text>`;
          svg.appendChild(ghost);
        }
      }

      if (e.type === "ball") {
        const g = document.createElementNS("http://www.w3.org/2000/svg", "g");
        g.innerHTML = `<circle r="1.3" fill="#fff"/><circle r="0.6" fill="#111"/>`;
        svg.appendChild(g);
        nodes[e.id] = g;
      } else {
        const g = document.createElementNS("http://www.w3.org/2000/svg", "g");
        const fill = e.team === "them" ? "#ff5470" : "#2fe37a";
        g.innerHTML = `<circle r="2.4" fill="${fill}" stroke="rgba(0,0,0,0.4)" stroke-width="0.3"/>
          <text y="0.95" text-anchor="middle" font-size="2.6" font-weight="700" fill="#06130a">${e.num || ""}</text>`;
        svg.appendChild(g);
        nodes[e.id] = g;
      }
    }
    const state = { t: 0, playing: true, speed: 1, raf: null, last: null, anim };
    const pos = (e, f) => {
      const p = e.path, ts = e.times || e.path.map((_, i) => i / (e.path.length - 1));
      if (f <= ts[0]) return p[0];
      if (f >= ts[ts.length - 1]) return p[p.length - 1];
      let i = 0;
      while (i < ts.length - 1 && f > ts[i + 1]) i++;
      const k = (f - ts[i]) / (ts[i + 1] - ts[i]);
      const s = k * k * (3 - 2 * k); // smoothstep
      return [
        p[i][0] + (p[i + 1][0] - p[i][0]) * s,
        p[i][1] + (p[i + 1][1] - p[i][1]) * s,
      ];
    };
    const paint = () => {
      const f = Math.min(state.t / anim.duration, 1);
      for (const e of anim.entities) {
        if (e.type === "cone" || e.type === "zone" || e.type === "arc" || e.type === "ring" || e.type === "label") continue;
        const [x, y] = pos(e, f);
        const n = nodes[e.id];
        if (e.type === "ball") n.setAttribute("transform", `translate(${x},${y})`);
        else n.setAttribute("transform", `translate(${x},${y})`);
      }
      if (state.onframe) state.onframe(f);
    };
    const loop = (ts) => {
      if (state.last == null) state.last = ts;
      const dt = (ts - state.last) / 1000;
      state.last = ts;
      if (state.playing) {
        state.t += dt * state.speed;
        if (state.t >= anim.duration) state.t = 0;
        paint();
      }
      state.raf = requestAnimationFrame(loop);
    };
    state.raf = requestAnimationFrame(loop);
    state.paint = paint;
    state.setPlaying = (p) => { state.playing = p; state.last = null; };
    state.setT = (f) => { state.t = f * anim.duration; paint(); };
    state.destroy = () => cancelAnimationFrame(state.raf);
    paint();
    Anim.instances.push(state);
    return state;
  },
  destroyAll() {
    for (const i of Anim.instances) i.destroy();
    Anim.instances = [];
  },
  thumb(anim) {
    // static mini diagram: dotted paths + start positions
    let inner = "";
    for (const e of anim.entities) {
      if (e.type === "cone") {
        inner += `<path d="M0,0 L1.6,2.6 L-1.6,2.6 Z" fill="${e.color || "#ff8a3d"}" transform="translate(${e.path[0][0]},${e.path[0][1]})"/>`;
        continue;
      }
      if (e.type === "zone") {
        inner += `<rect x="${e.rect[0]}" y="${e.rect[1]}" width="${e.rect[2]}" height="${e.rect[3]}" fill="${e.color ? e.color + "1c" : "rgba(255,255,255,0.045)"}" stroke="${e.color || "rgba(255,255,255,0.4)"}" stroke-width="0.35" stroke-dasharray="1.8 1.4"/>`;
        continue;
      }
      if (e.type === "ring") {
        inner += `<circle cx="${e.ring[0]}" cy="${e.ring[1]}" r="${e.ring[2]}" fill="rgba(255,138,61,0.07)" stroke="#ff8a3d" stroke-width="0.4"/>`;
        continue;
      }
      if (e.type === "arc") {
        const [cx, cy, r, dir] = e.arc;
        const sweep = dir === "right" ? 1 : 0;
        inner += `<path d="M ${cx},${cy - r} A ${r} ${r} 0 0 ${sweep} ${cx},${cy + r}" fill="none" stroke="rgba(255,255,255,0.45)" stroke-width="0.35" stroke-dasharray="1.6 1.4"/>`;
        continue;
      }
      const dash = e.type === "ball" ? 'stroke="rgba(255,255,255,0.5)" stroke-dasharray="1.6 1.6" stroke-width="0.45"' : 'stroke="rgba(47,227,122,0.35)" stroke-width="0.4"';
      inner += `<path d="M${e.path.map(p => p.join(",")).join(" L")}" fill="none" ${dash}/>`;
      const [x, y] = e.path[0];
      if (e.type === "ball") inner += `<circle cx="${x}" cy="${y}" r="1.2" fill="#fff"/>`;
      else {
        const fill = e.team === "them" ? "#ff5470" : "#2fe37a";
        inner += `<circle cx="${x}" cy="${y}" r="2.2" fill="${fill}"/><text x="${x}" y="${y + 0.9}" text-anchor="middle" font-size="2.4" font-weight="700" fill="#06130a">${e.num || ""}</text>`;
      }
    }
    return pitchSVG("th-" + Math.random().toString(36).slice(2, 7)) .replace("</svg>", inner + "</svg>");
  },

  /* shared clock for non-pitch concept visuals: paint(fraction 0..1), loops */
  _clock(seconds, paint) {
    const state = { t: 0, raf: null, last: null };
    const loop = (ts) => {
      if (state.last == null) state.last = ts;
      const dt = (ts - state.last) / 1000;
      state.last = ts;
      state.t = (state.t + dt) % seconds;
      paint(state.t / seconds);
      state.raf = requestAnimationFrame(loop);
    };
    state.raf = requestAnimationFrame(loop);
    state.destroy = () => cancelAnimationFrame(state.raf);
    Anim.instances.push(state);
    return state;
  },

  /* Weekly load pattern.
     week = { title, note, seconds, days: [{ day, tag, sub, load:0..1, color }] } */
  week(container, spec) {
    const days = spec.days;
    const n = days.length;
    const x0 = 5, x1 = 95, base = 50, top = 16;
    const cw = (x1 - x0) / n;
    let inner = `<rect x="1" y="1" width="98" height="62" rx="2" fill="#0e1a2b" stroke="rgba(255,255,255,0.25)" stroke-width="0.4"/>`;
    if (spec.title) inner += `<text x="5" y="7.5" font-size="3.4" font-weight="700" fill="#fff">${spec.title}</text>`;
    if (spec.note) inner += `<text x="5" y="12" font-size="2.4" fill="rgba(255,255,255,0.65)">${spec.note}</text>`;
    inner += `<text x="95" y="61.5" text-anchor="end" font-size="2.2" fill="rgba(255,255,255,0.5)">schematic load levels, not measured data</text>`;
    days.forEach((d, i) => {
      const cx = x0 + i * cw + cw / 2;
      const bw = Math.min(8, cw - 3);
      const h = 3 + d.load * (base - top - 3);
      inner += `<rect class="wk-bar" x="${(cx - bw / 2).toFixed(2)}" y="${(base - h).toFixed(2)}" width="${bw}" height="${h.toFixed(2)}" rx="0.8" fill="${d.color}" opacity="0.55"/>`;
      inner += `<text x="${cx.toFixed(2)}" y="${(base - h - 1.4).toFixed(2)}" text-anchor="middle" font-size="2.3" font-weight="700" fill="rgba(255,255,255,0.85)">${d.tag}</text>`;
      inner += `<text x="${cx.toFixed(2)}" y="${base + 3.8}" text-anchor="middle" font-size="2.6" font-weight="700" fill="#fff">${d.day}</text>`;
      inner += `<text x="${cx.toFixed(2)}" y="${base + 7.2}" text-anchor="middle" font-size="2.1" fill="rgba(255,255,255,0.65)">${d.sub}</text>`;
    });
    inner += `<line x1="${x0}" y1="${base}" x2="${x1}" y2="${base}" stroke="rgba(255,255,255,0.5)" stroke-width="0.4"/>`;
    inner += `<rect id="wk-sweep" x="${x0}" y="13" width="${cw.toFixed(2)}" height="${base - 13 + 9.5}" fill="rgba(255,255,255,0.10)"/>`;
    container.innerHTML = `<svg class="pitch" viewBox="0 0 100 64" preserveAspectRatio="xMidYMid meet">${inner}</svg>`;
    const svg = container.querySelector("svg");
    const sweep = svg.querySelector("#wk-sweep");
    const bars = [...svg.querySelectorAll(".wk-bar")];
    Anim._clock(spec.seconds || 7, (f) => {
      const i = Math.min(n - 1, Math.floor(f * n));
      sweep.setAttribute("x", (x0 + i * cw).toFixed(2));
      bars.forEach((b, bi) => b.setAttribute("opacity", bi === i ? "1" : "0.55"));
    });
  },

  /* Contact-point diagram: ball seen face-on from behind the kicker.
     nodes: [{id,x,y,w,h,title,sub,dot:[dx,dy],dir:[dx,dy]}], dot and dir are unit-ish vectors (x right, y down). */
  contact(container, spec) {
    let inner = `<rect x="1" y="1" width="98" height="62" rx="2" fill="#0e1a2b" stroke="rgba(255,255,255,0.25)" stroke-width="0.4"/>`;
    inner += `<defs><marker id="ct-arr" markerWidth="3.2" markerHeight="3.2" refX="2.4" refY="1.6" orient="auto"><path d="M0,0 L3.2,1.6 L0,3.2 Z" fill="#2fe37a"/></marker></defs>`;
    const norm = (v) => { const l = Math.hypot(v[0], v[1]) || 1; return [v[0] / l, v[1] / l]; };
    const cells = spec.nodes.map((nd) => {
      const cx = nd.x + nd.w / 2, cy = nd.y + nd.h / 2 - 2, r = 4.2;
      const d = norm(nd.dot), o = norm(nd.dir);
      const dx = (cx + d[0] * r).toFixed(2), dy = (cy + d[1] * r).toFixed(2);
      inner += `<g class="ct-cell" data-id="${nd.id}"><rect x="${nd.x}" y="${nd.y}" width="${nd.w}" height="${nd.h}" rx="1.5" fill="rgba(255,255,255,0.05)" stroke="rgba(255,255,255,0.3)" stroke-width="0.3"/>
        <circle cx="${cx}" cy="${cy}" r="${r}" fill="#fff" stroke="#0b111a" stroke-width="0.4"/>
        <line class="ct-ar" x1="${cx}" y1="${cy}" x2="${(cx + o[0] * 7.6).toFixed(2)}" y2="${(cy + o[1] * 7.6).toFixed(2)}" stroke="#2fe37a" stroke-width="0.9" stroke-dasharray="1.6 1" marker-end="url(#ct-arr)"/>
        <circle cx="${dx}" cy="${dy}" r="1.5" fill="#ff7a59" stroke="#0b111a" stroke-width="0.25"/>
        <text x="${cx}" y="${nd.y + nd.h - 6.5}" text-anchor="middle" font-size="2.5" font-weight="700" fill="#2fe37a"></text>
        <text x="${cx}" y="${nd.y + nd.h - 2.6}" text-anchor="middle" font-size="2.1" fill="rgba(255,255,255,0.75)"></text></g>`;
      return nd;
    });
    inner += `<text x="50" y="56.5" text-anchor="middle" font-size="2" fill="rgba(255,255,255,0.6)">Ball seen from behind the kicker. Orange dot: contact point.</text><text x="50" y="60" text-anchor="middle" font-size="2" fill="rgba(255,255,255,0.6)">Green arrow: where the ball goes. Directions only, no angles.</text>`;
    container.innerHTML = `<svg class="pitch" viewBox="0 0 100 64" preserveAspectRatio="xMidYMid meet">${inner}</svg>`;
    const svg = container.querySelector("svg");
    const gs = [...svg.querySelectorAll(".ct-cell")];
    gs.forEach((g, i) => { const t = g.querySelectorAll("text"); t[0].textContent = cells[i].title; t[1].textContent = cells[i].sub || ""; });
    const m = gs.length;
    Anim._clock(spec.seconds || 10, (f) => {
      const i = Math.min(m - 1, Math.floor(f * m));
      gs.forEach((g, gi) => { g.querySelector(".ct-ar").setAttribute("stroke-width", gi === i ? "1.5" : "0.8"); g.querySelector("rect").setAttribute("stroke", gi === i ? "#2fe37a" : "rgba(255,255,255,0.3)"); });
    });
  },

  /* Labelled node-arrow concept diagram with a travelling pulse.
     diagram = { seconds, nodes: [{id,x,y,w,h,title,sub}], edges: [{from,to,label}] } */
  diagram(container, spec) {
    if (spec.kind === "contact") return Anim.contact(container, spec);
    const byId = {};
    for (const nd of spec.nodes) byId[nd.id] = nd;
    const port = (a, b) => {
      const ax = a.x + a.w / 2, ay = a.y + a.h / 2;
      const bx = b.x + b.w / 2, by = b.y + b.h / 2;
      if (Math.abs(bx - ax) >= Math.abs(by - ay)) {
        return bx >= ax ? [a.x + a.w, ay, b.x, by] : [a.x, ay, b.x + b.w, by];
      }
      return by >= ay ? [ax, a.y + a.h, bx, b.y] : [ax, a.y, bx, b.y + b.h];
    };
    let inner = `<rect x="1" y="1" width="98" height="62" rx="2" fill="#0e1a2b" stroke="rgba(255,255,255,0.25)" stroke-width="0.4"/>`;
    inner += `<defs><marker id="dg-arr" markerWidth="3.2" markerHeight="3.2" refX="2.4" refY="1.6" orient="auto"><path d="M0,0 L3.2,1.6 L0,3.2 Z" fill="rgba(255,255,255,0.8)"/></marker></defs>`;
    const segs = spec.edges.map((e, i) => {
      const [x1, y1, x2, y2] = port(byId[e.from], byId[e.to]);
      inner += `<line class="dg-edge" data-i="${i}" x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" stroke="rgba(255,255,255,0.4)" stroke-width="0.4" marker-end="url(#dg-arr)"/>`;
      if (e.label) inner += `<text x="${((x1 + x2) / 2).toFixed(2)}" y="${((y1 + y2) / 2 - 1).toFixed(2)}" text-anchor="middle" font-size="2.2" fill="rgba(255,255,255,0.75)">${e.label}</text>`;
      return [x1, y1, x2, y2];
    });
    for (const nd of spec.nodes) {
      inner += `<rect x="${nd.x}" y="${nd.y}" width="${nd.w}" height="${nd.h}" rx="1.5" fill="rgba(255,255,255,0.07)" stroke="rgba(255,255,255,0.4)" stroke-width="0.35"/>`;
      const cx = nd.x + nd.w / 2;
      inner += `<text x="${cx}" y="${nd.y + (nd.sub ? nd.h / 2 - 0.6 : nd.h / 2 + 1.1)}" text-anchor="middle" font-size="2.7" font-weight="700" fill="#2fe37a">${nd.title}</text>`;
      if (nd.sub) inner += `<text x="${cx}" y="${nd.y + nd.h / 2 + 3}" text-anchor="middle" font-size="2.1" fill="rgba(255,255,255,0.7)">${nd.sub}</text>`;
    }
    inner += `<g id="dg-pulse"><circle r="1.2" fill="#fff"/><circle r="0.5" fill="#2fe37a"/></g>`;
    container.innerHTML = `<svg class="pitch" viewBox="0 0 100 64" preserveAspectRatio="xMidYMid meet">${inner}</svg>`;
    const svg = container.querySelector("svg");
    const pulse = svg.querySelector("#dg-pulse");
    const edges = [...svg.querySelectorAll(".dg-edge")];
    const m = segs.length;
    if (!m) { pulse.setAttribute("display", "none"); return; }
    Anim._clock(spec.seconds || 6, (f) => {
      const i = Math.min(m - 1, Math.floor(f * m));
      const k = f * m - i;
      const s = k * k * (3 - 2 * k);
      const [x1, y1, x2, y2] = segs[i];
      pulse.setAttribute("transform", `translate(${(x1 + (x2 - x1) * s).toFixed(2)},${(y1 + (y2 - y1) * s).toFixed(2)})`);
      edges.forEach((el, ei) => {
        el.setAttribute("stroke", ei === i ? "#2fe37a" : "rgba(255,255,255,0.4)");
        el.setAttribute("stroke-width", ei === i ? "0.7" : "0.4");
      });
    });
  },
};
