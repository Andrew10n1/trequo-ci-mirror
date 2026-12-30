/* Learn: live coaching articles from FIFA/DFB-style sources via RSS (rss2json), cached */

const LEARN_KEY = "pitchcraft.learn.v1";
const LEARN_SOURCES = [
  { id: "cv", name: "Coaches' Voice", color: "#2fe37a", url: "https://www.coachesvoice.com/feed/", site: "https://learning.coachesvoice.com/" },
  { id: "cvv", name: "Coaches' Voice video", color: "#ff5a5a", url: "https://www.youtube.com/feeds/videos.xml?channel_id=UCuR-ZdVJtF3muYhYUQ-he-Q", site: "https://www.youtube.com/@TheCoachesVoice" },
  { id: "gdn", name: "The Guardian", color: "#4aa8ff", url: "https://www.theguardian.com/football/rss", site: "https://www.theguardian.com/football" },
  { id: "bbc", name: "BBC Sport", color: "#d4f74a", url: "https://feeds.bbci.co.uk/sport/football/rss.xml", site: "https://www.bbc.co.uk/sport/football" },
  { id: "sky", name: "Sky Sports", color: "#ff8a3d", url: "https://www.skysports.com/rss/12040", site: "https://www.skysports.com/football" },
];
const LEARN_LINKS = [
  { name: "FIFA Training Centre", desc: "Free sessions, courses and analysis from FIFA", site: "https://training-centre.fifa.com/" },
  { name: "DFB Training", desc: "German FA coaching education and practice material", site: "https://training.dfb.de/" },
  { name: "UEFA Coaching", desc: "UEFA coaching convention and education", site: "https://www.uefa.com/inside-uefa/football-development/coaches/" },
  { name: "The FA Learning", desc: "England FA courses and resources", site: "https://learning.thefa.com/" },
];
const LEARN_TTL = 60 * 60 * 1000; // 1 hour

/* Relevance guard (2026-11-26, Instinct): the Sky feed is all-sport (rugby, F1, cricket) and general feeds
   can carry other sports. Keep only football URLs from the general publishers; Coaches' Voice sources are
   football coaching content already. */
function learnRelevant(srcId, link) {
  if (srcId !== "bbc" && srcId !== "sky" && srcId !== "gdn") return true;
  try { return new URL(link).pathname.toLowerCase().split("/").includes("football"); } catch { return false; }
}

function learnCache() { try { return JSON.parse(localStorage.getItem(LEARN_KEY)) || {}; } catch { return {}; } }
function learnSave(c) { localStorage.setItem(LEARN_KEY, JSON.stringify(c)); }

/* Decode publisher HTML entities (&quot; &amp; ...) so they never leak as literal text. */
function learnDecode(t) { const d = document.createElement("textarea"); d.innerHTML = String(t || ""); return d.value; }

async function learnFetch(source, force) {
  const cache = learnCache();
  const hit = cache[source.id];
  if (hit && !force && Date.now() - hit.t < LEARN_TTL) return hit.items;
  try {
    const api = "https://api.rss2json.com/v1/api.json?rss_url=" + encodeURIComponent(source.url);
    const res = await fetch(api);
    const data = await res.json();
    if (data.status !== "ok" || !data.items) throw new Error(data.message || "feed error");
    const items = data.items.filter(it => learnRelevant(source.id, it.link)).slice(0, 10).map(it => ({
      title: learnDecode(it.title),
      link: it.link,
      date: it.pubDate,
      img: (it.thumbnail || (it.enclosure && it.enclosure.link) || (it.content && (it.content.match(/<img[^>]+src="([^"]+)"/) || [])[1]) || ""),
      desc: learnDecode(String(it.description || "").replace(/<[^>]+>/g, " ")).replace(/\s+/g, " ").trim().slice(0, 420),
      src: source.id,
    }));
    cache[source.id] = { t: Date.now(), items };
    learnSave(cache);
    return items;
  } catch (e) {
    /* retain the last good copy for this source instead of dropping to nothing */
    if (hit && hit.items && hit.items.length) return hit.items;
    throw e;
  }
}

function renderLearn(container) {
  container.innerHTML = `
    <div class="page">
      <h1>Learn</h1>
      <p class="sub">Fresh coaching articles and content, pulled from the best sources.</p>
      <div class="chip-row" style="margin-top:12px">
        <button class="chip active" data-src="all">All</button>
        ${LEARN_SOURCES.map(s => `<button class="chip" data-src="${s.id}">${s.name}</button>`).join("")}
        <button class="chip" id="learn-refresh" style="color:var(--green)">↻ Refresh</button>
      </div>
      <div id="learn-feed"></div>
      <div class="card section">
        <h2>Official coaching hubs</h2>
        <p class="sub">FIFA, DFB, UEFA and more — always worth a deep dive.</p>
        ${LEARN_LINKS.map(l => `
          <a class="log-item" href="${l.site}" target="_blank" rel="noopener" style="text-decoration:none;color:var(--text)">
            <span><strong style="font-weight:600">${l.name}</strong><br/><span style="font-size:12.5px;color:var(--muted)">${l.desc}</span></span>
            <span style="color:var(--green)">↗</span>
          </a>`).join("")}
      </div>
    </div>`;

  const feedEl = document.getElementById("learn-feed");
  let filter = "all";

  const paint = () => {
    const cache = learnCache();
    let items = [];
    for (const s of LEARN_SOURCES) if (cache[s.id]) items = items.concat(cache[s.id].items);
    items.sort((a, b) => new Date(b.date) - new Date(a.date));
    items = items.filter(i => learnRelevant(i.src, i.link));
    if (filter !== "all") items = items.filter(i => i.src === filter);
    if (!items.length) { feedEl.innerHTML = `<p class="empty" id="learn-loading">Loading the latest articles…</p>`; return; }
    feedEl.innerHTML = items.map(i => {
      const s = LEARN_SOURCES.find(x => x.id === i.src);
      const d = new Date(i.date).toLocaleDateString([], { month: "short", day: "numeric" });
      return `
      <a class="learn-card" href="${i.link}" data-link="${encodeURIComponent(i.link)}" rel="noopener">
        ${i.img ? `<span class="learn-img" style="background-image:url('${i.img}')"></span>` : `<span class="learn-img noimg">⚽</span>`}
        <span class="learn-body">
          <span class="learn-src" style="color:${s.color}">${s.name}</span>
          <span class="learn-title">${i.title}</span>
          <span class="learn-date">${d}</span>
        </span>
      </a>`;
    }).join("");
  };

  feedEl.addEventListener("click", ev => {
    const a = ev.target.closest(".learn-card");
    if (!a) return;
    ev.preventDefault();
    const items = Object.values(learnCache()).flatMap(c => c.items || []);
    const it = items.find(x => encodeURIComponent(x.link) === a.dataset.link);
    if (it) learnOpenReader(it); else window.open(a.href, "_blank", "noopener");
  });

  container.querySelectorAll(".chip[data-src]").forEach(c => c.addEventListener("click", () => {
    filter = c.dataset.src;
    container.querySelectorAll(".chip[data-src]").forEach(x => x.classList.toggle("active", x.dataset.src === filter));
    paint();
  }));

  // Fetch sources one at a time: the rss2json free tier rate-limits concurrent
  // requests, so a parallel burst leaves only one source loaded. Sequential
  // fetching with a short pause gets every source and paints as each lands.
  const FEED_GAP_MS = 1100;
  const fetchAllSequential = async (force) => {
    let ok = 0;
    for (const s of LEARN_SOURCES) {
      try { await learnFetch(s, force); ok++; paint(); } catch (e) { /* last-good cache retained inside learnFetch */ }
      await new Promise(r => setTimeout(r, FEED_GAP_MS));
    }
    return ok;
  };
  const showFeedErrorIfEmpty = () => {
    if (!Object.keys(learnCache()).length && !feedEl.querySelector(".learn-card"))
      feedEl.innerHTML = `<p class="empty">Couldn't reach the feeds right now. Check your connection and tap Refresh.</p>`;
  };

  container.querySelector("#learn-refresh").addEventListener("click", () => {
    const hadCards = !!feedEl.querySelector(".learn-card");
    if (!hadCards) feedEl.innerHTML = `<p class="empty" id="learn-loading">Loading the latest articles…</p>`;
    fetchAllSequential(true).then(showFeedErrorIfEmpty);
  });

  paint();

  // refresh all sources in background, one at a time
  const hadSources = Object.keys(learnCache()).length;
  fetchAllSequential(false).then(ok => {
    if (!ok) { showFeedErrorIfEmpty(); return; }
    if (!hadSources && Object.keys(learnCache()).length) feedEl.scrollIntoView({ behavior: "smooth", block: "nearest" });
  });
}


/* In-app reader: summary card with video embed when the link is a YouTube video. The original stays one tap away. */
function learnVideoId(link) {
  try {
    const u = new URL(link);
    if (u.hostname === "youtu.be") return u.pathname.slice(1);
    if (/(^|\.)youtube\.com$/.test(u.hostname) && u.pathname === "/watch") return u.searchParams.get("v");
  } catch {}
  return "";
}
function learnOpenReader(it) {
  const esc = t => String(learnDecode(t)).replace(/[&<>"]/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
  const s = LEARN_SOURCES.find(x => x.id === it.src) || { name: "Source" };
  const vid = learnVideoId(it.link);
  const old = document.getElementById("learn-reader"); if (old) old.remove();
  const o = document.createElement("div");
  o.id = "learn-reader";
  o.style.cssText = "position:fixed;inset:0;z-index:9000;background:rgba(5,9,15,0.96);overflow:auto;padding:16px;display:flex;justify-content:centre";
  o.innerHTML = `<div class="card" style="max-width:640px;width:100%;height:max-content">
    <button class="tool-btn" id="lr-close" style="float:right">Close</button>
    <div class="sub">${esc(s.name)} · ${esc(new Date(it.date).toLocaleDateString())}</div>
    <h2 style="margin:6px 0 10px">${esc(it.title)}</h2>
    ${vid ? `<div style="position:relative;padding-top:56.25%;margin-bottom:10px"><iframe src="https://www.youtube-nocookie.com/embed/${encodeURIComponent(vid)}" style="position:absolute;inset:0;width:100%;height:100%;border:0;border-radius:12px" allow="encrypted-media;picture-in-picture" allowfullscreen referrerpolicy="strict-origin-when-cross-origin"></iframe></div>` : (it.img ? `<img src="${esc(it.img)}" alt="" style="width:100%;border-radius:12px;margin-bottom:10px">` : "")}
    ${it.desc ? `<p style="font-size:15px;line-height:1.55">${esc(it.desc)}${it.desc.length >= 420 ? "…" : ""}</p>` : ""}
    <p class="sub">This view shows the publisher's feed summary. ${vid ? "If the video does not play here, use Open original." : "The full article opens in a new tab."}</p>
    <a class="tool-btn" id="lr-open" href="${esc(it.link)}" target="_blank" rel="noopener" style="display:block;text-align:centre;margin-top:10px;background:var(--green);color:#06130a;border-color:var(--green);font-weight:600;text-decoration:none">Open original</a>
  </div>`;
  document.body.appendChild(o);
  o.querySelector("#lr-close").addEventListener("click", () => o.remove());
}
