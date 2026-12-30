/* Cross-match history (audit-fixes-data #18, 4 Dec 2026): per-match summaries, the same
   metric across matches, and per-opponent cards that reuse the scout note. Pure logic over
   the Match event shape ({ type, x, team, minute, player, receiver, xg? }); the only
   storage touch is load/save against localStorage. A summary is arithmetic over what was
   logged — goals, shots, provider xG when an event carries it, thirds — never an invented
   number. The scout note is the learner's own line, stored with the summary and shown again
   on the opponent's card. */
const HISTORY_KEY = "pitchcraft.match.history.v1";
const HISTORY_MAX = 200;

const MatchHistory = {
  load() {
    try {
      const raw = JSON.parse(localStorage.getItem(HISTORY_KEY)) || [];
      return (Array.isArray(raw) ? raw : []).filter(s => s && typeof s === "object");
    } catch { return []; }
  },
  save(list) {
    try { localStorage.setItem(HISTORY_KEY, JSON.stringify(list.slice(-HISTORY_MAX))); } catch { /* storage full or unavailable: the history is a bonus, never a crash */ }
  },
  all() { return this.load(); },
  /* The per-match summary for one event log. Opponent and note are the learner's words. */
  summaryFrom(events, opponent, note, at) {
    const list = Array.isArray(events) ? events : [];
    const s = {
      id: (at || Date.now()) + "-" + (opponent || "match"),
      at: at || Date.now(),
      opponent: String(opponent ?? "").trim(),
      n: 0, goalsUs: 0, goalsThem: 0, shotsUs: 0, shotsThem: 0, xgUs: 0, xgThem: 0,
      zonesUs: { defensive: 0, middle: 0, attacking: 0 },
      zonesThem: { defensive: 0, middle: 0, attacking: 0 },
      note: String(note ?? "").trim(),
    };
    for (const e of list) {
      if (!e) continue;
      s.n++;
      if (e.team !== "us" && e.team !== "them") continue;
      const us = e.team === "us";
      const type = String(e.type || "").toLowerCase();
      if (type === "goal") { if (us) s.goalsUs++; else s.goalsThem++; }
      if (type === "shot" || type === "goal") { if (us) s.shotsUs++; else s.shotsThem++; }
      if ((type === "shot" || type === "goal") && Number.isFinite(e.xg) && e.xg > 0 && e.xg <= 1) {
        if (us) s.xgUs += e.xg; else s.xgThem += e.xg;
      }
      const z = Number.isFinite(e.x)
        ? (e.x < 100 / 3 ? "defensive" : e.x < 100 * 2 / 3 ? "middle" : "attacking")
        : null;
      if (z) { if (us) s.zonesUs[z]++; else s.zonesThem[z]++; }
    }
    s.xgUs = Math.round(s.xgUs * 10000) / 10000;
    s.xgThem = Math.round(s.xgThem * 10000) / 10000;
    return s;
  },
  /* Archives the current log and returns the summary, or null when there is nothing to archive. */
  archive(events, opponent, note, at) {
    const s = this.summaryFrom(events, opponent, note, at);
    if (!s.n) return null;
    const list = this.load();
    list.push(s);
    this.save(list);
    return s;
  },
  last() {
    const list = this.load();
    return list.length ? list[list.length - 1] : null;
  },
  /* One metric across matches, oldest first: [{ at, opponent, value }]. */
  trend(metric) {
    const known = ["n", "goalsUs", "goalsThem", "shotsUs", "shotsThem", "xgUs", "xgThem"];
    if (!known.includes(metric)) return [];
    return this.load().map(s => ({ at: s.at, opponent: s.opponent, value: s[metric] || 0 }));
  },
  /* The opponent card: how many matches, the W/D/L record, the last result, and the latest
     scout note — the learner's own line, reused, never rewritten. */
  opponentCard(opponent) {
    const name = String(opponent ?? "").trim().toLowerCase();
    const matches = this.load().filter(s => String(s.opponent ?? "").trim().toLowerCase() === name);
    if (!matches.length) return null;
    let wins = 0, draws = 0, losses = 0;
    for (const m of matches) {
      if (m.goalsUs > m.goalsThem) wins++;
      else if (m.goalsUs < m.goalsThem) losses++;
      else draws++;
    }
    const last = matches[matches.length - 1];
    const result = last.goalsUs > last.goalsThem ? "W" : last.goalsUs < last.goalsThem ? "L" : "D";
    let latestNote = "";
    for (let i = matches.length - 1; i >= 0; i--) {
      if (matches[i].note) { latestNote = matches[i].note; break; }
    }
    return {
      opponent: last.opponent, matches: matches.length, wins, draws, losses,
      lastResult: result + " " + last.goalsUs + "-" + last.goalsThem,
      latestNote, lastAt: last.at,
    };
  },
  /* "vs last match" lines for a new summary against the most recent archived one. */
  vsLast(current) {
    const prev = this.last();
    if (!prev || !current) return [];
    const num = (v) => Number.isFinite(v) ? v : 0;
    const line = (label, a0, b0, digits) => { const a = num(a0), b = num(b0);
      const d = b - a;
      if (d === 0) return label + ": " + a + " → " + b + " (same)";
      const sign = d > 0 ? "+" : "";
      const fmt = (v) => (digits ? v.toFixed(digits) : String(v));
      return label + ": " + fmt(a) + " → " + fmt(b) + " (" + sign + fmt(d) + ")";
    };
    return [
      "vs last match (" + (prev.opponent || "unnamed") + "): "
        + line("shots (us)", prev.shotsUs, current.shotsUs, 0)
        + "; " + line("xG (us)", prev.xgUs, current.xgUs, 2)
        + "; " + line("goals (us)", prev.goalsUs, current.goalsUs, 0),
    ];
  },
};
