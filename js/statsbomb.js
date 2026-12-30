/* StatsBomb open-data parser (Dec 3 2026, Lane 1 — video + data study). Pure logic, no DOM, no network.
   Turns raw StatsBomb event JSON into the one event model the pitch visuals consume, plus the
   visual aggregates (pass map, shot map, heat zones) as point lists on the pitch — never tables.
   Source: StatsBomb Open Data (github.com/hudl/open-data), free open data under the StatsBomb Public Data User Agreement (no CC licence). Every file this
   parser reads or writes carries the attribution in its header; see
   docs/video-data-study/statsbomb-format.md for the model, the coordinate contract and the terms.

   Coordinate contract (read this before drawing anything): StatsBomb maps every event onto a
   120 x 80 pitch in yards, origin (0, 0) at the bottom-left corner as drawn, and the attacking
   direction is ALWAYS toward x = 120 — StatsBomb flips coordinates so the team in possession is
   always attacking right. So the raw x/y of both teams live in the same "attacking right" frame.
   A fixed-pitch view (one team attacks right all match, the other left) MUST flip the away team's
   points with fixedPoint(); drawing raw coordinates for both teams puts one team in the wrong half.
   y = 0 is one touchline, y = 80 the other; the goal attacked is centred on (120, 40).

   What the parser does NOT do: it never invents events, never scores a performance, never claims a
   pattern. A small or trimmed sample says so in its header (sample: true, full_event_count).

   Calibration delta (Dec 2026, data-analysis professional upgrade): when
   js/analysis-calibration.js is loaded BEFORE this file, the readings below
   append n, an uncertainty interval and a reliability grade A-D (event data
   only) to the original sentence, which is never rewritten. When it is not
   loaded, every reading returns exactly the pre-calibration string, so the
   Java mirror and older tests stay comparable. Load order is therefore:
   analysis-calibration.js, then statsbomb.js, then analysis-report.js.

   Audit-fixes-data delta (4 Dec 2026): the normalized event now also carries `recipient` /
   `recipientId` — the pass recipient from raw `pass.recipient`, or from an already-normalized
   file. The branch parser dropped it, so no pass network could be built from explicit
   passer -> receiver edges; the branch `passNetwork()` heuristic (next event is a Ball
   Receipt) stays untouched, and a missing recipient is "" — never an invented receiver. */

const StatsBomb = {
  PITCH: { length: 120, width: 80 },
  SOURCE: "StatsBomb Open Data",
  SOURCE_URL: "https://github.com/hudl/open-data",
  ATTRIBUTION: "Event data: StatsBomb Open Data (github.com/hudl/open-data).",
  HEAT_COLS: 6,
  HEAT_ROWS: 4,

  /* Event types that carry no on-ball action and are skipped, not parsed. Ball Receipt* and
     Pressure are kept when present: they have locations, but no aggregate below uses them.
     Note the real data spells it "Camera off" (lowercase o) — both casings are listed. */
  META_TYPES: ["Starting XI", "Half Start", "Half End", "Half Time", "Camera On", "Camera Off", "Camera off"],

  /* A pass with no outcome recorded completed; these outcomes mean it did not. */
  INCOMPLETE_PASS_OUTCOMES: ["Incomplete", "Out", "Pass Offside", "Unknown"],

  /* Type-specific sub-objects that can carry an outcome name, checked in this order. */
  OUTCOME_KEYS: ["pass", "shot", "duel", "dribble", "clearance", "interception",
    "goalkeeper", "foul_committed", "ball_recovery", "block", "miscontrol", "carry"],

  _num(v) {
    return typeof v === "number" && Number.isFinite(v) ? v : null;
  },

  _name(obj) {
    return obj && typeof obj.name === "string" ? obj.name : "";
  },

  _clamp(v, lo, hi) {
    return Math.min(hi, Math.max(lo, v));
  },
  _clampXg(v) { return v === null || v === undefined || !Number.isFinite(v) ? null : Math.min(1, Math.max(0, v)); },

  /* The calibration module, or null when it was not loaded before this file.
     typeof on an undeclared name is safe in browsers and in the test harness
     (which loads this file alone via new Function). */
  _cal() {
    return typeof AnalysisCalibration !== "undefined" && AnalysisCalibration ? AnalysisCalibration : null;
  },

  _endLocation(raw) {
    for (const key of ["pass", "shot", "carry"]) {
      const sub = raw[key];
      if (sub && Array.isArray(sub.end_location) && sub.end_location.length >= 2) {
        const x = this._num(sub.end_location[0]);
        const y = this._num(sub.end_location[1]);
        if (x !== null && y !== null) return [x, y];
      }
    }
    return [null, null];
  },

  _outcome(raw) {
    for (const key of this.OUTCOME_KEYS) {
      const sub = raw[key];
      if (sub && sub.outcome) return this._name(sub.outcome);
    }
    return "";
  },

  /* One raw StatsBomb event -> the normalized event, or null when it is meta, malformed or has
     no usable type. Events without a location are kept (hasLocation: false) so counts stay true;
     only the aggregates require a location.
     Accepts both shapes: raw StatsBomb JSON (type/team/player as { id, name } objects, location
     as [x, y]) and already-normalized events (type/team/player as plain strings, x/y as numbers),
     so a normalized file written by tools/statsbomb-import.js re-parses to the same events. */
  parseEvent(raw) {
    if (!raw || typeof raw !== "object" || Array.isArray(raw)) return null;
    if (typeof raw.type === "string") return this._parseNormalized(raw);
    const type = this._name(raw.type);
    if (!type || this.META_TYPES.includes(type)) return null;
    const loc = Array.isArray(raw.location) ? raw.location : [];
    const x = this._num(loc[0]);
    const y = this._num(loc[1]);
    const [endX, endY] = this._endLocation(raw);
    const shot = raw.shot && typeof raw.shot === "object" ? raw.shot : null;
    const pass = raw.pass && typeof raw.pass === "object" ? raw.pass : null;
    return {
      id: typeof raw.id === "string" ? raw.id : "",
      index: this._num(raw.index) === null ? -1 : raw.index,
      period: this._num(raw.period) === null ? 0 : raw.period,
      minute: this._num(raw.minute) === null ? 0 : raw.minute,
      second: this._num(raw.second) === null ? 0 : raw.second,
      timestamp: typeof raw.timestamp === "string" ? raw.timestamp : "",
      type,
      team: this._name(raw.team),
      teamId: this._num(raw.team && raw.team.id),
      player: this._name(raw.player),
      playerId: this._num(raw.player && raw.player.id),
      recipient: pass ? this._name(pass.recipient) : "",
      recipientId: pass ? this._num(pass.recipient && pass.recipient.id) : null,
      position: this._name(raw.position),
      playPattern: this._name(raw.play_pattern),
      x: x === null ? null : this._clamp(x, 0, this.PITCH.length),
      y: y === null ? null : this._clamp(y, 0, this.PITCH.width),
      endX: endX === null ? null : this._clamp(endX, 0, this.PITCH.length),
      endY: endY === null ? null : this._clamp(endY, 0, this.PITCH.width),
      outcome: this._outcome(raw),
      // Java StatsBombStore parity: VaepModel features need these two;
      // dropping them silently zeroed setPiece/underPressure in JS.
      passType: pass ? this._name(pass.type) : "",
      underPressure: raw.under_pressure === true,
      xg: shot ? this._clampXg(this._num(shot.statsbomb_xg)) : null,
      bodyPart: shot ? this._name(shot.body_part) : "",
      keyPassId: shot && typeof shot.key_pass_id === "string" ? shot.key_pass_id : "",
      hasLocation: x !== null && y !== null,
    };
  },

  /* Already-normalized event -> a checked copy, or null when the type is missing or meta. */
  _parseNormalized(raw) {
    const type = raw.type;
    if (!type || this.META_TYPES.includes(type)) return null;
    const x = this._num(raw.x);
    const y = this._num(raw.y);
    const endX = this._num(raw.endX);
    const endY = this._num(raw.endY);
    return {
      id: typeof raw.id === "string" ? raw.id : "",
      index: this._num(raw.index) === null ? -1 : raw.index,
      period: this._num(raw.period) === null ? 0 : raw.period,
      minute: this._num(raw.minute) === null ? 0 : raw.minute,
      second: this._num(raw.second) === null ? 0 : raw.second,
      timestamp: typeof raw.timestamp === "string" ? raw.timestamp : "",
      type,
      team: typeof raw.team === "string" ? raw.team : "",
      teamId: this._num(raw.teamId),
      player: typeof raw.player === "string" ? raw.player : "",
      playerId: this._num(raw.playerId),
      recipient: typeof raw.recipient === "string" ? raw.recipient : "",
      recipientId: this._num(raw.recipientId),
      position: typeof raw.position === "string" ? raw.position : "",
      playPattern: typeof raw.playPattern === "string" ? raw.playPattern : "",
      x: x === null ? null : this._clamp(x, 0, this.PITCH.length),
      y: y === null ? null : this._clamp(y, 0, this.PITCH.width),
      endX: endX === null ? null : this._clamp(endX, 0, this.PITCH.length),
      endY: endY === null ? null : this._clamp(endY, 0, this.PITCH.width),
      outcome: typeof raw.outcome === "string" ? raw.outcome : "",
      passType: typeof raw.passType === "string" ? raw.passType : "",
      underPressure: raw.underPressure === true,
      xg: this._clampXg(this._num(raw.xg)),
      bodyPart: typeof raw.bodyPart === "string" ? raw.bodyPart : "",
      keyPassId: typeof raw.keyPassId === "string" ? raw.keyPassId : "",
      hasLocation: x !== null && y !== null,
    };
  },

  /* A raw events array, or a { events: [...] } wrapper such as the bundled sample file.
     Never throws on bad input: { events: [], skipped: 0 } instead. */
  parseEvents(raw) {
    const arr = Array.isArray(raw) ? raw : (raw && Array.isArray(raw.events) ? raw.events : null);
    if (!arr) return { events: [], skipped: 0 };
    const events = [];
    let skipped = 0;
    for (const item of arr) {
      const ev = this.parseEvent(item);
      if (ev) events.push(ev);
      else skipped++;
    }
    return { events, skipped };
  },

  /* A normalized match file (as written by tools/statsbomb-import.js) -> { match, events }.
     The events inside are already normalized, so they are re-checked, not re-parsed from raw. */
  parseMatchFile(file) {
    if (!file || typeof file !== "object") return { match: null, events: [], skipped: 0 };
    const parsed = this.parseEvents(file.events || []);
    return { match: file.match || null, events: parsed.events, skipped: parsed.skipped };
  },

  eventsFor(events, team) {
    return (events || []).filter((e) => e && e.team === team);
  },

  located(events) {
    return (events || []).filter((e) => e && e.hasLocation);
  },

  isCompletePass(ev) {
    return !!ev && ev.type === "Pass" && !this.INCOMPLETE_PASS_OUTCOMES.includes(ev.outcome);
  },

  isGoal(ev) {
    return !!ev && ev.type === "Shot" && ev.outcome === "Goal";
  },

  /* Which third of the pitch an x coordinate sits in, from the attacking team's view. */
  third(x) {
    if (!Number.isFinite(x)) return "";
    if (x < 40) return "defensive";
    if (x < 80) return "middle";
    return "attacking";
  },

  /* Raw StatsBomb coordinates always attack right. Flip one team's points (x -> 120 - x,
     y -> 80 - y) to draw both teams on a single fixed pitch where the home team attacks right.
     Pass flip=true for the away team's events, false for the home team's. */
  fixedPoint(x, y, flip) {
    if (!Number.isFinite(x) || !Number.isFinite(y)) return { x: null, y: null };
    return flip
      ? { x: this.PITCH.length - x, y: this.PITCH.width - y }
      : { x, y };
  },

  /* The same flip applied to a whole normalized event, including its end point. */
  fixedEvent(ev, flip) {
    if (!ev) return null;
    const start = this.fixedPoint(ev.x, ev.y, flip);
    const end = this.fixedPoint(ev.endX, ev.endY, flip);
    return { ...ev, x: start.x, y: start.y, endX: end.x, endY: end.y };
  },

  /* Pass map: one point per pass, start -> end, with completion and progression.
     Progressive = the ball travels at least 10 yards toward the goal attacked (endX - x >= 10).
     Points keep raw coordinates; flip them with fixedEvent() before drawing on a fixed pitch. */
  passMap(events, team) {
    return this.located(this.eventsFor(events, team))
      .filter((e) => e.type === "Pass")
      .map((e) => ({
        x: e.x, y: e.y, endX: e.endX, endY: e.endY,
        minute: e.minute, second: e.second, player: e.player, period: e.period,
        complete: this.isCompletePass(e),
        forward: e.endX !== null && e.endX > e.x,
        progressive: e.endX !== null && (e.endX - e.x) >= 10,
      }));
  },

  /* Shot map: one point per shot, with xG, outcome and goal flag. endX/endY is where the shot
     ended (goal line / keeper / block); a goal is outcome "Goal", never inferred from xG. */
  shotMap(events, team) {
    return this.located(this.eventsFor(events, team))
      .filter((e) => e.type === "Shot")
      .map((e) => ({
        x: e.x, y: e.y, endX: e.endX, endY: e.endY,
        minute: e.minute, second: e.second, player: e.player, period: e.period,
        xg: e.xg, outcome: e.outcome, goal: e.outcome === "Goal", bodyPart: e.bodyPart,
      }));
  },

  /* Heat zones: a 6 x 4 grid of 20 x 20-yard cells over the 120 x 80 pitch. Every cell is
     returned (count 0 included) so the visual draws a full pitch, not a sparse list.
     share is the cell's share of the team's located events. */
  heatZones(events, team, cols, rows) {
    const c = Math.min(64, Math.max(1, Math.floor(cols) || this.HEAT_COLS));
    const r = Math.min(64, Math.max(1, Math.floor(rows) || this.HEAT_ROWS));
    const cellW = this.PITCH.length / c;
    const cellH = this.PITCH.width / r;
    const grid = [];
    for (let row = 0; row < r; row++) {
      for (let col = 0; col < c; col++) {
        grid.push({
          col, row,
          x0: col * cellW, y0: row * cellH,
          x1: (col + 1) * cellW, y1: (row + 1) * cellH,
          count: 0, share: 0,
        });
      }
    }
    const located = this.located(this.eventsFor(events, team));
    for (const e of located) {
      const col = Math.min(c - 1, Math.floor(e.x / cellW));
      const row = Math.min(r - 1, Math.floor(e.y / cellH));
      grid[row * c + col].count++;
    }
    for (const cell of grid) cell.share = located.length ? cell.count / located.length : 0;
    return grid;
  },

  /* Counts only, for labels next to a map. The maps above are the analysis; this is the caption. */
  summary(events) {
    const list = (events || []).filter((e) => e && typeof e === "object");
    const byType = Object.create(null);
    const byTeam = Object.create(null);
    for (const e of list) {
      byType[e.type] = (byType[e.type] || 0) + 1;
      byTeam[e.team] = (byTeam[e.team] || 0) + 1;
    }
    const shots = list.filter((e) => e.type === "Shot");
    const passes = list.filter((e) => e.type === "Pass");
    return {
      n: list.length,
      byType, byTeam,
      shots: shots.length,
      goals: shots.filter((e) => this.isGoal(e)).length,
      xgTotal: shots.reduce((sum, e) => sum + (e.xg || 0), 0),
      passes: passes.length,
      completePasses: passes.filter((e) => this.isCompletePass(e)).length,
    };
  },

  /* One attribution line for any screen that shows this data. */
  attribution(match) {
    const label = match && match.home_team && match.away_team
      ? `${match.home_team} v ${match.away_team}`
      : "this match";
    return `Event data: StatsBomb Open Data — ${label}. Free open data, github.com/hudl/open-data.`;
  },

  /* ---- Lane 6 deepening: the same analysis as StatsBombAnalysis.java (keep them in step). ----
     Two honest limits, as in the Java class: pressing is DERIVED (the stored files carry no
     under_pressure flag — a trigger is a Pressure event followed by an opponent pass, carry or
     receipt within 3 seconds and 10 yards), and a pass-network receiver is read off the next
     event (an edge counts only when the next event is a Ball Receipt by the same team, so edge
     counts are a lower bound on the real network). */

  _timeSeconds(ev) {
    return ev ? ev.minute * 60 + ev.second : 0;
  },

  _ordered(events) {
    return [...(events || [])].filter(Boolean).sort((a, b) => a.index - b.index);
  },

  _isBallReceipt(ev) {
    return !!ev && typeof ev.type === "string" && ev.type.startsWith("Ball Receipt");
  },

  /* Progressive passes for one team (at least 10 yards toward goal). */
  progressivePasses(events, team) {
    return this.passMap(events, team).filter((p) => p.progressive);
  },

  /* Most progressive passes by player, most first. */
  topProgressivePassers(events, team, limit) {
    const counts = {};
    for (const p of this.progressivePasses(events, team)) {
      if (p.player) counts[p.player] = (counts[p.player] || 0) + 1;
    }
    return Object.entries(counts)
      .map(([player, count]) => ({ player, count }))
      .sort((a, b) => b.count - a.count)
      .slice(0, limit || 99);
  },

  /* Most progressive carries by player, most first. (Java mirror has this too.) */
  topProgressiveCarriers(events, team, limit) {
    const counts = {};
    for (const c of this.carries(events, team)) {
      if (!c.progressive || !c.player) continue;
      counts[c.player] = (counts[c.player] || 0) + 1;
    }
    return Object.entries(counts)
      .map(([player, count]) => ({ player, count }))
      .sort((a, b) => b.count - a.count)
      .slice(0, limit || 99);
  },

  /* Most pressures by player, most first. (Java mirror has this too.) */
  topPressers(events, team, limit) {
    const counts = {};
    for (const e of this.pressures(events, team)) {
      if (e.player) counts[e.player] = (counts[e.player] || 0) + 1;
    }
    return Object.entries(counts)
      .map(([player, count]) => ({ player, count }))
      .sort((a, b) => b.count - a.count)
      .slice(0, limit || 99);
  },

  /* Carries for one team: every located Carry, with distance and progression. */
  carries(events, team) {
    return this.located(this.eventsFor(events, team))
      .filter((e) => e.type === "Carry" && e.endX !== null && e.endY !== null)
      .map((e) => ({
        player: e.player, minute: e.minute, second: e.second,
        x: e.x, y: e.y, endX: e.endX, endY: e.endY,
        distance: Math.hypot(e.endX - e.x, e.endY - e.y),
        progressive: (e.endX - e.x) >= 10,
      }));
  },

  /* Pressure events for one team (the raw material of the press). */
  pressures(events, team) {
    return (events || []).filter((e) => e && e.type === "Pressure" && e.team === team);
  },

  /* Pressing heat: the 6 x 4 grid over one team's Pressure events only. */
  pressingHeat(events, team) {
    return this.heatZones(this.pressures(events, team), team);
  },

  /* A team's passing network. Nodes sit at each player's average pass origin; an edge
     counts a completed pass whose next event in match order is a Ball Receipt by the
     same team. Edges are most-used first. */
  passNetwork(events, team) {
    const ordered = this._ordered(events);
    const sums = Object.create(null);
    const passCounts = Object.create(null);
    for (const e of ordered) {
      if (e.type !== "Pass" || e.team !== team || !e.hasLocation) continue;
      sums[e.player] = sums[e.player] || { x: 0, y: 0 };
      sums[e.player].x += e.x;
      sums[e.player].y += e.y;
      passCounts[e.player] = (passCounts[e.player] || 0) + 1;
    }
    const nodes = Object.entries(sums).map(([player, sum]) => ({
      player,
      x: sum.x / passCounts[player],
      y: sum.y / passCounts[player],
      passes: passCounts[player],
    }));
    const edges = Object.create(null);
    for (let i = 0; i < ordered.length; i++) {
      const e = ordered[i];
      if (e.type !== "Pass" || e.team !== team || !this.isCompletePass(e)) continue;
      if (!e.player) continue;
      let to = e.recipient || "";
      if (!to) {
        if (i + 1 >= ordered.length) continue;
        const next = ordered[i + 1];
        if (!this._isBallReceipt(next) || next.team !== team || !next.player) continue;
        to = next.player;
      }
      if (to === e.player) continue;
      const key = `${e.player}\u0000${to}`;
      edges[key] = (edges[key] || 0) + 1;
    }
    const edgeList = Object.entries(edges)
      .map(([key, count]) => {
        const [from, to] = key.split("\u0000");
        return { from, to, count };
      })
      .sort((a, b) => b.count - a.count);
    /* Coverage denominator for calibration: completed passes by this team,
       and how many of them a link could be traced for. The traced share is
       a completeness measure, not a sampled rate, so no interval is put on
       it — only n, coverage and the reliability grade that follows. */
    const completedPasses = ordered.filter(
      (e) => e.type === "Pass" && e.team === team && this.isCompletePass(e) && e.player
    ).length;
    const tracedPasses = edgeList.reduce((sum, e) => sum + e.count, 0);
    const coverage = completedPasses ? tracedPasses / completedPasses : null;
    const cal = this._cal();
    const rel = cal ? cal.reliability({ n: completedPasses, coverage }) : null;
    return {
      nodes,
      edges: edgeList,
      completedPasses,
      tracedPasses,
      coverage,
      reliabilityGrade: rel ? rel.grade : null,
      reading() {
        if (!edgeList.length) {
          const base = "No completed pass link could be traced — no pass was followed by a receipt.";
          return cal ? base + cal.suffix([`n=${completedPasses} completed passes`, "reliability D"]) : base;
        }
        const top = edgeList[0];
        let line = `${top.from} → ${top.to} ${top.count}${top.count === 1 ? " time" : " times"} — the most-used link.`;
        if (edgeList.length > 1) {
          const second = edgeList[1];
          line += ` Next: ${second.from} → ${second.to} ${second.count}.`;
        }
        line += " Links count only passes followed by a receipt, so this is a lower bound.";
        if (cal) {
          line += cal.suffix([
            `n=${completedPasses} completed passes`,
            `${tracedPasses} traced (${cal.pct(coverage)} coverage)`,
            `reliability ${rel.grade}`,
          ]);
        }
        return line;
      },
    };
  },

  /* Pressing triggers for one team (derived — see the note above). A trigger is a Pressure
     event followed, in the same period, by an opponent pass, carry or receipt within 3
     seconds and 10 yards. One trigger per pressure event at most. */
  pressingTriggers(events, pressingTeam) {
    const ordered = this._ordered(events);
    const out = [];
    for (let i = 0; i < ordered.length; i++) {
      const pressure = ordered[i];
      if (!pressure || pressure.type !== "Pressure" || pressure.team !== pressingTeam) continue;
      if (!pressure.hasLocation) continue;
      const pressTime = this._timeSeconds(pressure);
      for (let j = i + 1; j < ordered.length; j++) {
        const next = ordered[j];
        if (!next) continue;
        if (next.period !== pressure.period) break;
        const dt = this._timeSeconds(next) - pressTime;
        if (dt > 3) break;
        if (dt <= 0) continue;
        if (next.team === pressingTeam) continue;
        if (!(next.type === "Pass" || next.type === "Carry" || this._isBallReceipt(next))) continue;
        if (!next.hasLocation) continue;
        if (Math.hypot(next.x - pressure.x, next.y - pressure.y) > 10) continue;
        let outcome;
        if (next.type === "Pass") outcome = this.isCompletePass(next) ? "played through" : "forced error";
        else if (next.type === "Carry") outcome = "carried out";
        else outcome = "received under pressure";
        out.push({
          pressurePlayer: pressure.player, pressedPlayer: next.player,
          minute: next.minute, second: next.second, outcome,
          x: next.x, y: next.y, eventId: next.id || "",
        });
        break;
      }
    }
    return out;
  },

  /* One line on a team's pressing: how often it met the ball, and what that won. */
  pressingReading(triggers, pressureCount, team) {
    const name = team || "This team";
    const cal = this._cal();
    if (!triggers || !triggers.length) {
      const base = `${name} pressed ${pressureCount}${pressureCount === 1 ? " time" : " times"}, and no press met the ball within 3 seconds and 10 yards.`;
      return cal ? base + cal.suffix(["n=0 presses met the ball", "reliability D"]) : base;
    }
    const forced = triggers.filter((t) => t.outcome === "forced error").length;
    const base = `${name} pressed ${this._plural(pressureCount, "time", "times")}; ${this._plural(triggers.length, "press", "presses")} met the ball, and ${forced} forced ${forced === 1 ? "an error" : "errors"}.`;
    if (!cal) return base;
    const w = cal.wilson(forced, triggers.length);
    return base + cal.suffix([
      `n=${triggers.length} presses met the ball`,
      `forced-error rate ${cal.pct(w.rate)}, ${w.level}% Wilson interval ${cal.pct(w.lo)}-${cal.pct(w.hi)}`,
      `reliability ${w.reliability.grade}`,
    ]);
  },

  /* Angle subtended at the goalposts (120, 36) and (120, 44), in degrees. */
  goalAngle(x, y) {
    const ax = 120 - x, ay = 36 - y, bx = 120 - x, by = 44 - y;
    const dot = ax * bx + ay * by;
    const la = Math.hypot(ax, ay), lb = Math.hypot(bx, by);
    if (!la || !lb) return 0;
    return (Math.acos(Math.max(-1, Math.min(1, dot / (la * lb)))) * 180) / Math.PI;
  },

  /* Every shot for one team with its context, in match order, plus a plain-language reading. */
  xgContext(events, team) {
    const ordered = this._ordered(events);
    const out = [];
    for (let i = 0; i < ordered.length; i++) {
      const e = ordered[i];
      if (!e || e.type !== "Shot" || e.team !== team || !e.hasLocation) continue;
      const distance = Math.hypot(120 - e.x, 40 - e.y);
      const central = Math.abs(40 - e.y) <= 12;
      let preceding = "";
      for (let j = i - 1; j >= 0; j--) {
        const prev = ordered[j];
        if (!prev || !prev.type) continue;
        const player = prev.player || "an opponent";
        if (prev.type === "Pass") preceding = `a ${player} pass`;
        else if (prev.type === "Carry") preceding = `a ${player} carry`;
        else if (prev.type === "Duel") preceding = `a ${player} duel`;
        else if (prev.type === "Ball Recovery") preceding = `a ${player} recovery`;
        else if (prev.type === "Interception") preceding = `a ${player} interception`;
        else if (prev.type === "Clearance") preceding = `a ${player} clearance`;
        else preceding = `a ${prev.type.toLowerCase()} by ${player}`;
        break;
      }
      const xg = e.xg === null || e.xg === undefined ? 0 : e.xg;
      const hasXg = e.xg !== null && e.xg !== undefined;
      const goal = this.isGoal(e);
      let reading;
      if (!hasXg) {
        reading = "No xG recorded for this shot — the data does not say how good a chance it was.";
      } else {
        const part = e.bodyPart || "Shot";
        reading = `${part} from ${this._plural(Math.round(distance), "yard", "yards")}, ${central ? "central" : "wide"} — ${xg.toFixed(2)} xG.`;
        if (xg <= 0) reading += " A chance from here almost never goes in.";
        else {
          const tries = Math.round(1 / xg);
          reading += tries <= 1
            ? " A chance like this goes in most of the time."
            : ` A chance like this goes in about once in ${tries} tries.`;
        }
        if (preceding) reading += ` After ${preceding}.`;
        if (goal) reading += " And it went in.";
      }
      out.push({
        player: e.player, minute: e.minute, second: e.second,
        xg, hasXg, distanceYards: distance, angleDegrees: this.goalAngle(e.x, e.y),
        bodyPart: e.bodyPart || "", precedingAction: preceding, goal, central,
        eventId: e.id || "", reading,
      });
    }
    return out;
  },

  /* A team's total xG and its plain reading. */
  teamXgReading(events, team) {
    const shots = this.shotMap(events, team);
    const total = shots.reduce((sum, p) => sum + (p.xg || 0), 0);
    const goals = shots.filter((p) => p.goal).length;
    const name = team || "This team";
    const cal = this._cal();
    if (!shots.length) {
      const base = `${name} had no shots in this file.`;
      return cal ? base + cal.suffix(["n=0 shots", "reliability D"]) : base;
    }
    const worth = Math.round(total);
    const worthText = worth === 0 ? "less than a goal's" : worth === 1 ? "one goal's" : `${worth} goals'`;
    const base = `${name} created ${total.toFixed(2)} xG from ${shots.length}${shots.length === 1 ? " shot" : " shots"} — about ${worthText} worth of chances — and scored ${goals}.`;
    if (!cal) return base;
    /* Shots with no xG recorded are excluded from the calibrated sum and
       counted, never silently treated as 0 xG chances. The interval is an
       approx predictive range for goals from chances like these
       (Poisson-binomial normal approximation), not a finishing verdict. */
    const x = cal.xgSum(shots.map((p) => ({ xg: p.xg, goal: p.goal })));
    if (!x.valid) {
      return base + cal.suffix([
        `n=0 of ${shots.length} shots carry xG`,
        "no xG interval",
        "reliability D",
      ]);
    }
    return base + cal.suffix([
      `n=${x.n} shots with xG${x.missing ? `, ${x.missing} without xG excluded` : ""}`,
      `approx ${x.level}% range ${cal.num(x.lo)}-${cal.num(x.hi)} goals from chances like these`,
      `reliability ${x.reliability.grade}`,
    ]);
  },

  /* ---- Deepening 2 (Dec 3 2026): direction/lanes, line height, tempo, set pieces,
     decision scenarios. Same rules as the Java mirror (keep them in step).
     Honest limits, as in the Java class:
     - A defensive line height is read off the team's own defensive actions in the
       attacking-right frame (each event is flipped so its team attacks toward x = 120,
       so x measures distance from that team's own goal). Fewer than 5 defensive
       actions is too few to read a line.
     - Set-piece groups read play_pattern only. A trimmed sample keeps only some events,
       so a group count is the sample's, never the match total.
     - Scenarios never use the event before or after a moment: a trimmed sample drops
       most events, so adjacency in the file is not adjacency in the match. Every
       scenario verdict is computed from the moment itself (its xG, its pattern group,
       the team's line) and says which sample it comes from. */

  /* Which width lane a y coordinate sits in, from the attacking team's view. */
  lane(y) {
    if (!Number.isFinite(y)) return "";
    if (y < this.PITCH.width / 3) return "left";
    if (y < (2 * this.PITCH.width) / 3) return "centre";
    return "right";
  },

  /* Pass direction by end point: forward is 2+ yards toward goal, backward 2+ yards
     back, anything else lateral. */
  passDirection(pass) {
    if (!pass || pass.endX === null || pass.endX === undefined) return "";
    const dx = pass.endX - pass.x;
    if (dx > 2) return "forward";
    if (dx < -2) return "backward";
    return "lateral";
  },

  /* Pass direction and lane split for one team: counts and completion by lane
     (left/centre/right by origin) and by direction (forward/backward/lateral). */
  passDirectionAndLanes(events, team) {
    const cal = this._cal();
    const passes = this.passMap(events, team).filter((p) => p.endX !== null && p.endX !== undefined);
    const byLane = ["left", "centre", "right"].map((lane) => {
      const inLane = passes.filter((p) => this.lane(p.y) === lane);
      const complete = inLane.filter((p) => p.complete).length;
      const w = cal ? cal.wilson(complete, inLane.length) : null;
      return {
        lane, passes: inLane.length, complete,
        completePct: inLane.length ? Math.round((100 * complete) / inLane.length) : 0,
        completeInterval: w && w.valid ? { lo: w.lo, hi: w.hi, level: w.level } : null,
        reliabilityGrade: w ? w.reliability.grade : null,
      };
    });
    const byDirection = ["forward", "backward", "lateral"].map((direction) => {
      const inDir = passes.filter((p) => this.passDirection(p) === direction);
      const complete = inDir.filter((p) => p.complete).length;
      const w = cal ? cal.wilson(complete, inDir.length) : null;
      return {
        direction, passes: inDir.length, complete,
        completeInterval: w && w.valid ? { lo: w.lo, hi: w.hi, level: w.level } : null,
        reliabilityGrade: w ? w.reliability.grade : null,
      };
    });
    const total = passes.length;
    const completeTotal = passes.filter((p) => p.complete).length;
    const completion = cal ? cal.wilson(completeTotal, total) : null;
    const busiest = byLane.reduce((best, l) => (l.passes > best.passes ? l : best), byLane[0]);
    const forward = byDirection.find((d) => d.direction === "forward");
    return {
      byLane, byDirection,
      calibration: completion,
      reading() {
        if (!total) {
          const base = `${team || "This team"} made no located passes in this file.`;
          return cal ? base + cal.suffix(["n=0 located passes", "reliability D"]) : base;
        }
        const base = `${team || "This team"} passed most through the ${busiest.lane} (${busiest.passes} of ${total}, ${busiest.complete} completed). `
          + `${forward.passes} of ${total} went forward.`;
        if (!cal) return base;
        return base + cal.suffix([
          `n=${total} located passes`,
          `completion ${cal.pct(completion.rate)}, ${completion.level}% Wilson interval ${cal.pct(completion.lo)}-${cal.pct(completion.hi)}`,
          `reliability ${completion.reliability.grade}`,
        ]);
      },
    };
  },

  /* Defensive actions: the event types a defensive line is read off. Pressure is not
     one of them — the press has its own analysis (pressingTriggers). */
  DEFENSIVE_ACTION_TYPES: ["Duel", "Interception", "Ball Recovery", "Clearance", "Foul Committed"],

  /* Defensive line height for one team: the mean x of its defensive actions (0 = on its
     own goal line, 120 = on the opponent's), the highest action, and the split by period.
     Under 5 actions the numbers are returned but the reading says the line cannot be read. */
  defensiveLineHeight(events, team) {
    // reading() runs later with `this` as the result object, not StatsBomb —
    // capture the plural helper here, while `this` is still StatsBomb.
    const plural = (n, singular, pluralForm) => this._plural(n, singular, pluralForm);
    const actions = this.located(this.eventsFor(events, team))
      .filter((e) => this.DEFENSIVE_ACTION_TYPES.includes(e.type));
    const xs = actions.map((e) => e.x);
    const mean = xs.length ? xs.reduce((a, b) => a + b, 0) / xs.length : 0;
    const highest = xs.length ? Math.max(...xs) : 0;
    const periods = [...new Set(actions.map((e) => e.period))].sort((a, b) => a - b)
      .map((period) => {
        const inPeriod = actions.filter((e) => e.period === period);
        const px = inPeriod.map((e) => e.x);
        return { period, count: inPeriod.length, meanX: px.reduce((a, b) => a + b, 0) / px.length };
      });
    const band = mean < 40 ? "deep" : mean < 80 ? "in the middle third" : "high";
    const cal = this._cal();
    const meanCal = cal ? cal.meanInterval(xs) : null;
    return {
      count: actions.length, meanX: mean, highestX: highest, byPeriod: periods,
      meanInterval: meanCal && meanCal.valid
        ? { lo: meanCal.lo, hi: meanCal.hi, level: meanCal.level, sd: meanCal.sd, method: meanCal.method }
        : null,
      reliabilityGrade: meanCal ? meanCal.reliability.grade : null,
      reading() {
        const name = team || "This team";
        if (actions.length < 5) {
          const base = `${name} has only ${plural(actions.length, "defensive action", "defensive actions")} in this file — too few to read a line from.`;
          return cal ? base + cal.suffix([`n=${actions.length}`, "reliability D"]) : base;
        }
        const base = `${name} defended ${band} — ${actions.length} defensive actions averaged ${mean.toFixed(0)} yards from their own goal (highest ${highest.toFixed(0)}).`;
        if (!cal || !meanCal.valid) return base;
        return base + cal.suffix([
          `n=${actions.length}`,
          `${meanCal.level}% interval for the mean ${cal.num(meanCal.lo, 0)}-${cal.num(meanCal.hi, 0)} yards`,
          `reliability ${meanCal.reliability.grade}`,
        ]);
      },
    };
  },

  /* Tempo by 15-minute block for one team: events, passes and completed passes per band.
     Minutes past 90 sit in the last band; events with no minute are counted, not placed.
     Minute 0 counts as no minute here, deliberately: the normalized model defaults a
     missing minute to 0, so 0 cannot be told apart from the opening minute — and the
     bundled sample's minute-0 cluster is the trimming artifact (the first 30 passes,
     29 of them Croatia's), so counting it would manufacture a tempo swing from the
     sample's shape, not the match's. */
  tempoByBlock(events, team) {
    // reading() runs later with `this` as the result object, not StatsBomb —
    // capture the plural helper here, while `this` is still StatsBomb.
    const plural = (n, singular, pluralForm) => this._plural(n, singular, pluralForm);
    const labels = ["0–15", "15–30", "30–45", "45–60", "60–75", "75–90"];
    const blocks = labels.map((label, band) => ({ band, label, events: 0, passes: 0, completePasses: 0 }));
    let unknownMinute = 0;
    for (const e of this.eventsFor(events, team)) {
      if (!e || e.minute <= 0) { unknownMinute++; continue; }
      const band = Math.min(5, Math.floor((e.minute - 1) / 15));
      blocks[band].events++;
      if (e.type === "Pass") {
        blocks[band].passes++;
        if (this.isCompletePass(e)) blocks[band].completePasses++;
      }
    }
    const withEvents = blocks.filter((b) => b.events > 0);
    const busiest = withEvents.reduce((best, b) => (b.events > best.events ? b : best), withEvents[0] || null);
    const quietest = withEvents.reduce((best, b) => (b.events < best.events ? b : best), withEvents[0] || null);
    /* Calibration for tempo is completeness, not an interval on a count in a
       fixed band: n placed events, the share that could be placed (minute
       known), and the grade that follows. A trimmed sample's bands are the
       sample's bands however large n is. */
    const placed = blocks.reduce((sum, b) => sum + b.events, 0);
    const totalEvents = placed + unknownMinute;
    const coverage = totalEvents ? placed / totalEvents : null;
    const cal = this._cal();
    const rel = cal ? cal.reliability({ n: placed, coverage }) : null;
    return {
      blocks, unknownMinute,
      totalEvents, coverage,
      reliabilityGrade: rel ? rel.grade : null,
      busiest: busiest ? busiest.band : -1,
      quietest: quietest ? quietest.band : -1,
      reading() {
        const name = team || "This team";
        if (!busiest) {
          const base = `${name} has no events with a minute in this file.`;
          return cal ? base + cal.suffix([`n=0 placed events`, "reliability D"]) : base;
        }
        let line = `${name} were busiest in ${busiest.label} (${plural(busiest.events, "event", "events")}, ${plural(busiest.passes, "pass", "passes")})`;
        if (quietest && quietest.band !== busiest.band) line += ` and quietest in ${quietest.label} (${plural(quietest.events, "event", "events")})`;
        line += ".";
        if (cal) {
          line += cal.suffix([
            `n=${placed} placed events`,
            `${unknownMinute} without a usable minute`,
            `reliability ${rel.grade}`,
          ]);
        }
        return line;
      },
    };
  },

  /* Set-piece groups for one team, by play_pattern (anything but Regular Play or blank).
     Each group: its events, the minutes they fell in, and the shots, xG and goals it produced.
     shotMinutes lists only the shots' minutes — the group's minutes are every event's. */
  setPieceGroups(events, team) {
    const groups = {};
    for (const e of this.eventsFor(events, team)) {
      const pattern = e.playPattern || "";
      if (!pattern || pattern === "Regular Play") continue;
      groups[pattern] = groups[pattern] || { pattern, events: 0, minutes: [], shots: 0, shotMinutes: [], xg: 0, goals: 0, shotXgs: [] };
      const g = groups[pattern];
      g.events++;
      if (e.minute > 0) g.minutes.push(e.minute);
      if (e.type === "Shot") {
        g.shots++;
        if (e.minute > 0) g.shotMinutes.push(e.minute);
        g.xg += e.xg || 0;
        g.shotXgs.push({ xg: e.xg === undefined ? null : e.xg, goal: this.isGoal(e) });
        if (this.isGoal(e)) g.goals++;
      }
    }
    const out = Object.values(groups).sort((a, b) => b.events - a.events);
    const cal = this._cal();
    for (const g of out) {
      g.minutes.sort((a, b) => a - b);
      g.shotMinutes.sort((a, b) => a - b);
      const x = cal ? cal.xgSum(g.shotXgs) : null;
      g.calibration = x
        ? {
          n: x.n, missing: x.missing,
          lo: x.valid ? x.lo : null, hi: x.valid ? x.hi : null, level: x.level,
          reliabilityGrade: x.reliability.grade, method: x.method,
        }
        : null;
      g.reading = `${g.pattern} — ${this._plural(g.events, "event", "events")}, ${g.shots} shot${g.shots === 1 ? "" : "s"}, ${g.xg.toFixed(2)} xG, ${g.goals} goal${g.goals === 1 ? "" : "s"}.`;
      if (cal) {
        g.reading += x.valid
          ? cal.suffix([
            `n=${x.n} shots with xG${x.missing ? `, ${x.missing} without xG excluded` : ""}`,
            `approx ${x.level}% range ${cal.num(x.lo)}-${cal.num(x.hi)} goals`,
            `reliability ${x.reliability.grade}`,
          ])
          : cal.suffix([`n=0 shots with xG`, "reliability D"]);
      }
      delete g.shotXgs;
    }
    return out;
  },

  /* ---- Decision scenarios from real events. ---- */

  /* "1 event" / "N events" — counts are rendered in learner-facing text, so the
     singular must be right at the source (deepening 4: the tempo scenario said
     "1 events"). Integer counts go through this helper; decimals keep the plural
     ("1.0 yards" is correct English, "1 yards" is not). */
  _plural(n, singular, plural) {
    return `${n} ${n === 1 ? singular : plural}`;
  },

  /* Display word for a pass direction ("forward" -> "forwards"). */
  _directionWord(direction) {
    if (direction === "forward") return "forwards";
    if (direction === "backward") return "backwards";
    return "sideways";
  },

  _slug(text) {
    return (text || "").toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "");
  },

  _scenarioId(slug, kind, minute) {
    return `sb:${slug}:${kind}-${minute}`;
  },

  _xgPhrase(xg) {
    if (xg === null || xg === undefined) return "";
    if (xg >= 0.5) return "most of the time";
    const tries = Math.max(2, Math.round(1 / xg));
    return `about once in ${tries} tries`;
  },

  _xgOptions(xg) {
    const correct = this._xgPhrase(xg);
    const candidates = [
      "most of the time",
      "about once in 2 tries",
      "about once in 4 tries",
      "about once in 10 tries",
      "about once in 30 tries",
      "almost never",
    ];
    const distractors = candidates.filter((c) => c !== correct).slice(0, 2);
    return { correct, distractors };
  },

  _scenarioBase(id, theme, title, setup, question, sources, judgment, cues, options, check) {
    return {
      id, theme, title, setup, question,
      sources, judgment,
      players: [], arrows: [],
      cues, options, check,
    };
  },

  _source(slug, matchLabel, sampleNote) {
    return [{
      id: `statsbomb-${slug}`,
      ref: `StatsBomb Open Data — ${matchLabel}${sampleNote ? ` (sample: ${sampleNote})` : ""}`,
      backs: "The minute, player, location and xG of this moment.",
    }];
  },

  _pressOutcomeText(outcome, pressedPlayer) {
    if (outcome === "forced error") return "Forced an error — the pass went astray.";
    if (outcome === "carried out") return `Carried out — ${pressedPlayer} ran past the press.`;
    if (outcome === "received under pressure") return `Received under pressure — the ball arrived at a marked ${pressedPlayer}.`;
    return "Played through — the pass beat the press.";
  },

  _pressOutcomePhrase(outcome) {
    if (outcome === "forced error") return "went astray";
    if (outcome === "carried out") return "was carried out";
    if (outcome === "received under pressure") return "was received under pressure";
    return "was played through";
  },

  _judgment() {
    return "The verdict is what the data shows, not a coaching judgment. The sources back the numbers; the coaching read is yours to make.";
  },

  /* Decision scenarios drawn from one match's events, in DecisionEngine JSON shape
     (id/theme/title/setup/question/sources/judgment/cues/options), so they load straight
     into the Decision Trainer. One scenario per fact the data supports:
     - the best chance per team (its xG, not what happened next),
     - each set-piece pattern that produced 2+ shots for a team,
     - each team's defensive line, when it has 5+ defensive actions,
     - the longest carry, or the fact that no carry was progressive,
     - each team's tempo swing, when the busiest 15-minute band has 5+ events
       and at least twice the quietest band's,
     - each team's passing lane, when one lane carries 60%+ of 8+ passes,
     - each team's first press that met the ball, when there is one,
     - each team's progressive-pass leader, when one player has 2+ progressive
       passes, strictly ahead of the next, with at least two passers (deepening 4),
     - each team's finishing against its chances, when it took 5+ shots, created
       at least a goal's worth of xG, and the goals differ from that worth by 1+
       (deepening 4),
     - each team's pass direction, when one direction carries 50%+ of 8+ located
       passes, strictly ahead of the next (deepening 4).
     Nothing here reads the event before or after a moment (see the note above). */
  scenarios(events, homeTeam, awayTeam, matchLabel, sampleNote) {
    const ordered = this._ordered(events);
    if (!ordered.length) return [];
    const slug = this._slug(`${homeTeam || ""} v ${awayTeam || ""}`)
      + (/\b(19|20)\d\d\b/.test(matchLabel || "") ? `-${(matchLabel.match(/\b(19|20)\d\d\b/) || [""])[0]}` : "");
    const label = matchLabel || `${homeTeam || "?"} v ${awayTeam || "?"}`;
    const sources = this._source(slug, label, sampleNote || "");
    const out = [];

    // Best chance per team: the xG is the verdict, not the outcome.
    for (const team of [homeTeam, awayTeam]) {
      if (!team) continue;
      const shots = this.xgContext(ordered, team).filter((s) => s.hasXg && s.xg > 0);
      if (!shots.length) continue;
      const best = shots.reduce((top, s) => (s.xg > top.xg ? s : top), shots[0]);
      const { correct, distractors } = this._xgOptions(best.xg);
      const where = best.central ? "central" : "wide";
      const tries = best.xg >= 0.5
        ? "most of the time"
        : `about once in ${Math.max(2, Math.round(1 / best.xg))} tries`;
      out.push(this._scenarioBase(
        `sb:${slug}:shot-${this._slug(team)}-${best.minute}`,
        "Reading the data",
        `${best.player}'s ${best.xg.toFixed(2)} xG chance`,
        `${best.minute}' — ${best.player}, ${best.bodyPart || "shot"}, ${this._plural(Math.round(best.distanceYards), "yard", "yards")}, ${where}, ${best.xg.toFixed(2)} xG.${best.goal ? " It went in." : " It did not go in."} ${label}.`,
        "You are the coach. What do you take from this chance?",
        sources, this._judgment(),
        [
          { id: "xg", t: `${best.xg.toFixed(2)} xG — the best chance ${team} had in this file`, key: true, why: "xG says how often a chance like this goes in; the outcome of this one does not change that." },
          { id: "spot", t: `${Math.round(best.distanceYards)} yards, ${where}`, key: true, why: "Distance and angle are what make the chance, not who took it." },
          { id: "minute", t: `It is minute ${best.minute}`, key: false, why: "The minute matters for the score, not for how good the chance was." },
        ],
        [
          { id: "read", t: `A chance like this goes in ${correct}.`, v: "strong", why: `${best.xg.toFixed(2)} xG means a chance like this goes in ${tries}. (event ${best.eventId}, ${best.minute}'.)`, cost: "None — this is what the numbers say." },
          { id: "alt1", t: `A chance like this goes in ${distractors[0]}.`, v: "risky", why: `That rate does not match ${best.xg.toFixed(2)} xG. Say the number first, then the read.`, cost: "You would misread the chance." },
          { id: "alt2", t: `A chance like this goes in ${distractors[1]}.`, v: "risky", why: `That rate does not match ${best.xg.toFixed(2)} xG. Say the number first, then the read.`, cost: "You would misread the chance." },
        ],
        `Say the number out loud: ${best.xg.toFixed(2)} xG. Then find the shot in the sample — ${best.minute}', ${best.player}, event ${best.eventId} — and check the distance and angle yourself.`
      ));
    }

    // Set-piece patterns that produced 2+ shots for a team.
    for (const team of [homeTeam, awayTeam]) {
      if (!team) continue;
      const groups = this.setPieceGroups(ordered, team).filter((g) => g.shots >= 2)
        .sort((a, b) => b.shots - a.shots).slice(0, 2);
      for (const g of groups) {
        const firstMinute = g.minutes.length ? g.minutes[0] : 0;
        out.push(this._scenarioBase(
          `sb:${slug}:setpiece-${this._slug(team)}-${this._slug(g.pattern)}-${firstMinute}`,
          "Set-pieces",
          `${team}'s ${g.pattern}`,
          `${label}. ${team} from ${g.pattern}: ${this._plural(g.events, "event", "events")}, ${g.shots} shots, ${g.xg.toFixed(2)} xG, ${g.goals} goal${g.goals === 1 ? "" : "s"} in this file. Shot minutes: ${g.shotMinutes.join("', ")}'.`,
          `What did ${team}'s ${g.pattern} produce in this file?`,
          sources, this._judgment(),
          [
            { id: "count", t: `${g.shots} shots from ${g.pattern}`, key: true, why: "Count the shots first — a set-piece is judged by what it creates." },
            { id: "trim", t: "This file is a sample, so the count is the sample's, not the match's", key: true, why: "A trimmed file keeps only some events. Never present a sample count as a match total." },
            { id: "minute", t: `First one at ${firstMinute}'`, key: false, why: "When the first one fell does not say how dangerous the routine was." },
          ],
          [
            { id: "read", t: `${g.shots} shots, ${g.goals} goal${g.goals === 1 ? "" : "s"}, ${g.xg.toFixed(2)} xG.`, v: "strong", why: `That is the count in this file: ${g.shots} shots at ${g.shotMinutes.join("', ")}', ${g.xg.toFixed(2)} xG.`, cost: "None — this is what the numbers say." },
            { id: "alt1", t: "No shots came from it.", v: "risky", why: `There were ${g.shots} shots from ${g.pattern} in this file. Count before you judge.`, cost: "You would miss a threat that is there." },
            { id: "alt2", t: g.goals === 0 ? "A goal came from it." : "No goals at all.", v: "risky", why: g.goals === 0 ? `No goal came from ${g.pattern} in this file — ${g.shots} shots, ${g.xg.toFixed(2)} xG, none in.` : `${g.goals} goal${g.goals === 1 ? "" : "s"} did come from ${g.pattern} in this file.`, cost: "You would misstate the outcome." },
          ],
          `Name the ${g.shots} shots from ${g.pattern} — minutes ${g.shotMinutes.join("', ")}' — and say the xG total (${g.xg.toFixed(2)}) from memory.`
        ));
      }
    }

    // Defensive line per team, when there is enough to read.
    for (const team of [homeTeam, awayTeam]) {
      if (!team) continue;
      const line = this.defensiveLineHeight(ordered, team);
      if (line.count < 5) continue;
      const band = line.meanX < 40 ? "deep" : line.meanX < 80 ? "in the middle third" : "high";
      // The two distractors are the two bands that are not the true one.
      const alt1Band = band === "deep" ? "high" : "deep";
      const alt2Band = band === "in the middle third" ? "high" : "in the middle third";
      const alt1Text = alt1Band === "high" ? "High — they pressed in the final third."
        : "Deep — they sat on their own goal line.";
      const alt2Text = alt2Band === "high" ? "High — they pressed in the final third."
        : "In the middle third.";
      const deepest = this.located(this.eventsFor(ordered, team))
        .filter((e) => this.DEFENSIVE_ACTION_TYPES.includes(e.type))
        .reduce((low, e) => (e.x < low.x ? e : low));
      out.push(this._scenarioBase(
        `sb:${slug}:line-${this._slug(team)}-${deepest.minute}`,
        "Defensive shape",
        `${team} defended ${band}`,
        `${label}. ${team}'s ${line.count} defensive actions in this file averaged ${line.meanX.toFixed(0)} yards from their own goal (deepest: ${deepest.type} by ${deepest.player}, ${deepest.minute}', x=${deepest.x.toFixed(0)}).`,
        `Where did ${team} defend in this file?`,
        sources, this._judgment(),
        [
          { id: "mean", t: `Average defensive action ${line.meanX.toFixed(0)} yards from their own goal`, key: true, why: "The mean of the defensive actions is the line. One action is an anecdote." },
          { id: "trim", t: "This file is a sample, so the line is the sample's, not the match's", key: true, why: "A trimmed file keeps only some defensive actions. Never present a sample line as a match line." },
          { id: "minute", t: `Deepest action at ${deepest.minute}'`, key: false, why: "One deep clearance does not set the line — the average does." },
        ],
        [
          { id: "read", t: `${band === "deep" ? "Deep" : band === "high" ? "High" : "In the middle third"} — ${line.meanX.toFixed(0)} yards out on average.`, v: "strong", why: `${line.count} defensive actions averaged ${line.meanX.toFixed(0)} yards from their own goal. That is ${band}.`, cost: "None — this is what the numbers say." },
          { id: "alt1", t: alt1Text, v: "risky", why: `The average defensive action was ${line.meanX.toFixed(0)} yards out, not ${alt1Band}.`, cost: "You would set the wrong line." },
          { id: "alt2", t: alt2Text, v: "risky", why: `The average defensive action was ${line.meanX.toFixed(0)} yards out, not ${alt2Band}.`, cost: "You would set the wrong line." },
        ],
        `Name two of ${team}'s defensive actions and their x — then say the average (${line.meanX.toFixed(0)}) from memory.`
      ));
    }

    // Carries: the longest progressive carry, or the fact that there was none.
    const allCarries = this.carries(ordered, homeTeam).concat(this.carries(ordered, awayTeam));
    const progressive = allCarries.filter((c) => c.progressive);
    if (progressive.length) {
      const top = progressive.reduce((best, c) => (c.distance > best.distance ? c : best), progressive[0]);
      const team = (this.carries(ordered, homeTeam).includes(top)) ? homeTeam : awayTeam;
      out.push(this._scenarioBase(
        this._scenarioId(slug, "carry", top.minute),
        "Reading the data",
        `${top.player}'s ${top.distance.toFixed(1)}-yard carry`,
        `${top.minute}' — ${top.player} (${team}) carries from (${top.x.toFixed(0)}, ${top.y.toFixed(0)}) to (${top.endX.toFixed(0)}, ${top.endY.toFixed(0)}): ${top.distance.toFixed(1)} yards, ${top.endX - top.x >= 10 ? "10+ yards toward goal" : ""}. ${label}.`,
        "What does this carry tell you?",
        sources, this._judgment(),
        [
          { id: "rule", t: "Progressive is 10+ yards toward goal", key: true, why: "The rule is the same one the pass map uses — 10 yards toward the goal attacked." },
          { id: "dist", t: `${top.distance.toFixed(1)} yards, ${Math.round(top.endX - top.x)} toward goal`, key: true, why: "Distance alone is not progression — it has to go toward goal." },
          { id: "minute", t: `It is minute ${top.minute}`, key: false, why: "The minute does not change whether the carry progressed the ball." },
        ],
        [
          { id: "read", t: "Progressive — 10+ yards toward goal.", v: "strong", why: `The carry travelled ${top.distance.toFixed(1)} yards, ${Math.round(top.endX - top.x)} of them toward goal. That is progressive by the 10-yard rule.`, cost: "None — this is what the numbers say." },
          { id: "alt1", t: "Not progressive — too short.", v: "risky", why: `${Math.round(top.endX - top.x)} yards toward goal clears the 10-yard rule.`, cost: "You would miss ball progression that is there." },
          { id: "alt2", t: "Sideways — no progress toward goal.", v: "risky", why: `The carry ended ${Math.round(top.endX - top.x)} yards further toward goal than it started.`, cost: "You would misread the direction." },
        ],
        `Say the rule first (10+ yards toward goal), then the carry: ${top.player}, ${top.minute}', ${top.distance.toFixed(1)} yards.`
      ));
    } else {
      const longest = allCarries.length
        ? allCarries.reduce((best, c) => (c.distance > best.distance ? c : best), allCarries[0])
        : null;
      out.push(this._scenarioBase(
        this._scenarioId(slug, "carry-none", longest ? longest.minute : 0),
        "Reading the data",
        "No progressive carries",
        longest
          ? `${label}. No carry in this file travelled 10+ yards toward goal — the longest was ${longest.distance.toFixed(1)} yards (${longest.player}, ${longest.minute}').`
          : `${label}. No carries in this file at all.`,
        "What does that mean for how the ball was progressed?",
        sources, this._judgment(),
        [
          { id: "rule", t: "Progressive is 10+ yards toward goal", key: true, why: "The rule is the same one the pass map uses — 10 yards toward the goal attacked." },
          { id: "longest", t: longest ? `Longest carry ${longest.distance.toFixed(1)} yards` : "No carries recorded", key: true, why: "The longest carry is the check — if it falls short of 10, none was progressive." },
          { id: "minute", t: longest ? `Longest at ${longest.minute}'` : "No carries recorded", key: false, why: "When the longest carry fell does not change that none was progressive." },
        ],
        [
          { id: "read", t: "Nobody progressed the ball by carrying.", v: "strong", why: longest ? `The longest carry was ${longest.distance.toFixed(1)} yards (${longest.player}, ${longest.minute}') — under the 10-yard rule, none was progressive.` : "There are no carries in this file, so none was progressive.", cost: "None — this is what the numbers say." },
          { id: "alt1", t: "Several progressive carries.", v: "risky", why: "No carry in this file travelled 10+ yards toward goal. Count before you claim." , cost: "You would invent progression that is not there." },
          { id: "alt2", t: "At least one carry beat the 10-yard rule.", v: "risky", why: longest ? `The longest carry was ${longest.distance.toFixed(1)} yards — under 10.` : "There are no carries in this file.", cost: "You would invent progression that is not there." },
        ],
        longest
          ? `Say the longest carry from memory: ${longest.player}, ${longest.minute}', ${longest.distance.toFixed(1)} yards — and why it is not progressive.`
          : "Say it plainly: no carries in this file, so no progressive carries."
      ));
    }

    // Tempo: a real swing in the game's rhythm — busiest band 5+ events and
    // at least twice the quietest band's. A flat file, or a single busy band
    // with nothing to compare it to, says nothing about rhythm, so no scenario.
    for (const team of [homeTeam, awayTeam]) {
      if (!team) continue;
      const tempo = this.tempoByBlock(ordered, team);
      if (tempo.busiest < 0 || tempo.quietest < 0 || tempo.quietest === tempo.busiest) continue;
      const busy = tempo.blocks[tempo.busiest];
      const quiet = tempo.blocks[tempo.quietest];
      if (busy.events < 5 || quiet.events < 1 || busy.events < 2 * quiet.events) continue;
      out.push(this._scenarioBase(
        `sb:${slug}:tempo-${this._slug(team)}-${tempo.busiest}`,
        "Tempo",
        `${team} went quiet in ${quiet.label}`,
        `${label}. ${team} were busiest in ${busy.label} (${this._plural(busy.events, "event", "events")}, ${this._plural(busy.passes, "pass", "passes")}) and quietest in ${quiet.label} (${this._plural(quiet.events, "event", "events")}) in this file.`,
        `When were ${team} busiest — and when did they go quiet?`,
        sources, this._judgment(),
        [
          { id: "busy", t: `Busiest: ${this._plural(busy.events, "event", "events")} in ${busy.label}`, key: true, why: "The busiest band sets the tempo of the file." },
          { id: "quiet", t: `Quietest: ${this._plural(quiet.events, "event", "events")} in ${quiet.label}`, key: true, why: "The quiet band is the contrast — a swing needs both ends." },
          { id: "trim", t: "This file is a sample, so the bands are the sample's, not the match's", key: true, why: "A trimmed file keeps only some events. Never present a sample band as a match band." },
        ],
        [
          { id: "read", t: `Busiest in ${busy.label} (${busy.events} events), quietest in ${quiet.label} (${quiet.events}).`, v: "strong", why: `${this._plural(busy.events, "event", "events")} in ${busy.label} against ${quiet.events} in ${quiet.label}: the busiest band had more than twice the quietest. That is a swing, not noise.`, cost: "None — this is what the numbers say." },
          { id: "alt1", t: `Busiest in ${quiet.label}, quietest in ${busy.label}.`, v: "risky", why: `It is the other way round: ${busy.events} events fell in ${busy.label}, ${quiet.events} in ${quiet.label}. Say the bands first, then the read.`, cost: "You would read the game backwards." },
          { id: "alt2", t: "Steady all game — no real swing.", v: "risky", why: `${busy.events} against ${quiet.events} is more than double. A swing that big is the story of the rhythm.`, cost: "You would miss the quiet spell." },
        ],
        `Say both bands from memory: busiest ${busy.label} (${this._plural(busy.events, "event", "events")}), quietest ${quiet.label} (${this._plural(quiet.events, "event", "events")}).`
      ));
    }

    // Passing lanes: one lane used for 60%+ of the team's passes (8+ passes).
    // Below that the split is a preference, not a pattern worth defending.
    for (const team of [homeTeam, awayTeam]) {
      if (!team) continue;
      const split = this.passDirectionAndLanes(ordered, team);
      const total = split.byLane.reduce((n, l) => n + l.passes, 0);
      if (total < 8) continue;
      const top = split.byLane.reduce((best, l) => (l.passes > best.passes ? l : best), split.byLane[0]);
      if (top.passes * 100 < 60 * total) continue;
      const second = split.byLane.filter((l) => l !== top)
        .reduce((best, l) => (l.passes > best.passes ? l : best), split.byLane.filter((l) => l !== top)[0]);
      const share = Math.floor((100 * top.passes) / total);
      const others = split.byLane.filter((l) => l !== top).map((l) => `${l.passes} ${l.lane}`).join(", ");
      out.push(this._scenarioBase(
        `sb:${slug}:lanes-${this._slug(team)}-${top.lane}`,
        "Passing lanes",
        `${team} played ${share}% through the ${top.lane}`,
        `${label}. ${team} made ${total} located passes in this file: ${top.passes} through the ${top.lane} (${top.complete} completed), ${others}.`,
        `Where did ${team} play their football?`,
        sources, this._judgment(),
        [
          { id: "lane", t: `${top.passes} of ${total} passes through the ${top.lane}`, key: true, why: "The busiest lane is the shape of the team's play in this file." },
          { id: "completion", t: `${top.complete} of ${top.passes} completed through the ${top.lane}`, key: true, why: "A lane that is used but not completed is a different story from one that works." },
          { id: "trim", t: "This file is a sample, so the split is the sample's, not the match's", key: true, why: "A trimmed file keeps only some passes. Never present a sample split as a match split." },
        ],
        [
          { id: "read", t: `${share}% through the ${top.lane} — ${top.passes} of ${total} passes.`, v: "strong", why: `${top.passes} of ${total} passes went through the ${top.lane}, ${top.complete} completed. That is the pattern, not a guess.`, cost: "None — this is what the numbers say." },
          { id: "alt1", t: `Most through the ${second.lane}.`, v: "risky", why: `Only ${second.passes} of ${total} went through the ${second.lane}. Count the lanes before you name one.`, cost: "You would set up against the wrong side." },
          { id: "alt2", t: "Evenly spread across all three lanes.", v: "risky", why: `${share}% through the ${top.lane} is not even. A 60%+ lane is a shape, not a spread.`, cost: "You would miss where the play actually goes." },
        ],
        `Say the lane and the share from memory: ${top.lane}, ${share}% of ${total} passes.`
      ));
    }

    // Pressing: the first press that met the ball. One trigger is enough —
    // the scenario is about reading that one moment, and the cues carry the totals.
    for (const team of [homeTeam, awayTeam]) {
      if (!team) continue;
      const triggers = this.pressingTriggers(ordered, team);
      if (!triggers.length) continue;
      const first = triggers[0];
      const forced = triggers.filter((t) => t.outcome === "forced error").length;
      const pressCount = ordered.filter((e) => e && e.team === team && e.type === "Pressure").length;
      const altOutcome = first.outcome === "played through" ? "forced error" : "played through";
      out.push(this._scenarioBase(
        `sb:${slug}:press-${this._slug(team)}-${first.minute}`,
        "Pressing",
        `${first.pressurePlayer}'s press on ${first.pressedPlayer}`,
        `${label}. ${first.minute}' — ${first.pressurePlayer} presses ${first.pressedPlayer} at (${Math.round(first.x)}, ${Math.round(first.y)}). ${team} pressed ${this._plural(pressCount, "time", "times")} in this file; ${this._plural(triggers.length, "press", "presses")} met the ball, ${forced} forced ${forced === 1 ? "an error" : "errors"}.`,
        `What did ${first.pressurePlayer}'s press win?`,
        sources, this._judgment(),
        [
          { id: "trigger", t: `${first.minute}': ${first.pressurePlayer} presses ${first.pressedPlayer}`, key: true, why: "The trigger is the moment — who pressed whom, and when." },
          { id: "totals", t: `${triggers.length}${triggers.length === 1 ? " press met the ball, " : " presses met the ball, "}${forced}${forced === 1 ? " forced an error" : " forced errors"}`, key: true, why: "One trigger is an anecdote; the count says whether the press kept working." },
          { id: "trim", t: "This file is a sample, so the count is the sample's, not the match's", key: true, why: "A trimmed file keeps only some presses. Never present a sample count as a match count." },
        ],
        [
          { id: "read", t: this._pressOutcomeText(first.outcome, first.pressedPlayer), v: "strong", why: `${first.pressurePlayer} pressed ${first.pressedPlayer} at ${first.minute}', and the ball ${this._pressOutcomePhrase(first.outcome)}. (event ${first.eventId}, ${first.minute}'.)`, cost: "None — this is what the numbers say." },
          { id: "alt1", t: this._pressOutcomeText(altOutcome, first.pressedPlayer), v: "risky", why: `That is not what happened: the ball ${this._pressOutcomePhrase(first.outcome)} at ${first.minute}'.`, cost: "You would misread what the press won." },
          { id: "alt2", t: "No press met the ball.", v: "risky", why: `${triggers.length}${triggers.length === 1 ? " press met the ball" : " presses met the ball"} in this file — the first at ${first.minute}'. A press that meets the ball is a fact, not a guess.`, cost: "You would miss a press that worked." },
        ],
        `Say the first press that met the ball from memory: ${first.pressurePlayer} on ${first.pressedPlayer}, ${first.minute}', and what happened.`
      ));
    }

    // ---- Deepening 4 (2026-12-04): three more readings become scenarios. ----

    // Progressive-pass leader: one player clearly ahead (2+ progressive passes,
    // strictly more than the next, at least two passers). A tie at the top, or a
    // lone passer, names no leader — the data does not support one.
    for (const team of [homeTeam, awayTeam]) {
      if (!team) continue;
      const leaders = this.topProgressivePassers(ordered, team, 2);
      if (leaders.length < 2) continue;
      const leader = leaders[0];
      const second = leaders[1];
      if (leader.count < 2 || leader.count <= second.count) continue;
      const total = this.progressivePasses(ordered, team).length;
      out.push(this._scenarioBase(
        `sb:${slug}:progpass-${this._slug(team)}-${this._slug(leader.player)}`,
        "Reading the data",
        `${leader.player}'s ${leader.count} progressive passes`,
        `${label}. ${team} made ${total} progressive passes in this file (10+ yards toward goal). ${leader.player} made ${leader.count}; next was ${second.player} with ${second.count}.`,
        `Who progressed the ball most by passing for ${team}?`,
        sources, this._judgment(),
        [
          { id: "leader", t: `${leader.player} — ${this._plural(leader.count, "progressive pass", "progressive passes")}`, key: true, why: "The leader is the one with the most progressive passes — count first, name second." },
          { id: "total", t: `${this._plural(total, "progressive pass", "progressive passes")} in this file for ${team}`, key: true, why: "The total is the check — the leader's share only means something against it." },
          { id: "trim", t: "This file is a sample, so the count is the sample's, not the match's", key: true, why: "A trimmed file keeps only some passes. Never present a sample count as a match total." },
        ],
        [
          { id: "read", t: `${leader.player} — ${this._plural(leader.count, "progressive pass", "progressive passes")}.`, v: "strong", why: `${leader.player} made ${leader.count} of the team's ${total} progressive passes. That is the most — the next was ${second.player} with ${second.count}.`, cost: "None — this is what the numbers say." },
          { id: "alt1", t: `${second.player} — ${this._plural(second.count, "progressive pass", "progressive passes")}.`, v: "risky", why: `${second.player} made ${second.count}, fewer than ${leader.player}'s ${leader.count}. Count before you name a leader.`, cost: "You would name the wrong passer." },
          { id: "alt2", t: "Nobody — no progressive passes.", v: "risky", why: `There were ${total} progressive passes in this file — ${leader.player} made ${leader.count} of them.`, cost: "You would miss progression that is there." },
        ],
        `Say the leader from memory: ${leader.player}, ${leader.count} of ${total} progressive passes.`
      ));
    }

    // Finishing against the chances: the goals against the xG worth. Only when the
    // gap is real — 5+ shots, at least a goal's worth created, goals differ from
    // that worth by 1+. A team that scored what it created says nothing worth
    // defending, so no scenario.
    for (const team of [homeTeam, awayTeam]) {
      if (!team) continue;
      const shots = this.shotMap(ordered, team);
      if (shots.length < 5) continue;
      const total = shots.reduce((sum, p) => sum + (p.xg || 0), 0);
      const goals = shots.filter((p) => p.goal).length;
      const worth = Math.round(total);
      if (worth < 1 || Math.abs(goals - worth) < 1) continue;
      const over = goals > worth;
      const worthText = worth === 1 ? "one goal's" : `${worth} goals'`;
      const goalsWorth = goals === 1 ? "one goal's" : `${goals} goals'`;
      out.push(this._scenarioBase(
        `sb:${slug}:xggoals-${this._slug(team)}`,
        "Finishing",
        `${team} scored ${goals} from ${total.toFixed(2)} xG`,
        `${label}. ${team} created ${total.toFixed(2)} xG from ${shots.length} shots in this file — about ${worthText} worth of chances — and scored ${goals}.`,
        `Did ${team} finish above or below their chances?`,
        sources, this._judgment(),
        [
          { id: "xg", t: `${total.toFixed(2)} xG from ${shots.length} shots`, key: true, why: "xG says what the chances were worth; the goals do not change that." },
          { id: "goals", t: `Scored ${goals}`, key: true, why: "The goals are the outcome — the question is what the chances were worth." },
          { id: "trim", t: "This file is a sample, so the totals are the sample's, not the match's", key: true, why: "A trimmed file keeps only some shots. Never present a sample total as a match total." },
        ],
        [
          { id: "read", t: `About ${worthText} worth of chances — and scored ${goals}.`, v: "strong", why: `Created ${total.toFixed(2)} xG from ${shots.length} shots — about ${worthText} worth — and scored ${goals}. That is finishing ${over ? "above" : "below"} the chances.`, cost: "None — this is what the numbers say." },
          { id: "alt1", t: `About ${goalsWorth} worth of chances — and scored ${goals}.`, v: "risky", why: `The chances were worth about ${worthText}, not ${goalsWorth}. The goals do not change what the chances were worth.`, cost: "You would judge the chances by the scoreline." },
          { id: "alt2", t: over ? "Below their chances — scored fewer than they created." : "Above their chances — scored more than they created.", v: "risky", why: over ? `They scored ${goals} from about ${worthText} worth — more than the chances, not fewer.` : `They scored ${goals} from about ${worthText} worth — fewer than the chances, not more.`, cost: "You would read the finishing backwards." },
        ],
        `Say both numbers from memory: ${total.toFixed(2)} xG from ${shots.length} shots, ${goals} goals.`
      ));
    }

    // Pass direction: one direction carries the play (50%+ of 8+ located passes,
    // strictly ahead of the next). Below that the split is a balance, not a shape.
    for (const team of [homeTeam, awayTeam]) {
      if (!team) continue;
      const split = this.passDirectionAndLanes(ordered, team);
      const total = split.byLane.reduce((n, l) => n + l.passes, 0);
      if (total < 8) continue;
      const dirs = [...split.byDirection].sort((a, b) => b.passes - a.passes);
      const top = dirs[0];
      const second = dirs[1];
      const third = dirs[2];
      if (top.passes * 2 < total || top.passes <= second.passes) continue;
      const count = (name) => split.byDirection.find((d) => d.direction === name).passes;
      out.push(this._scenarioBase(
        `sb:${slug}:direction-${this._slug(team)}-${top.direction}`,
        "Pass direction",
        `${team} passed mostly ${this._directionWord(top.direction)}`,
        `${label}. ${team} made ${total} located passes in this file: ${count("backward")} backwards, ${count("forward")} forwards, ${count("lateral")} sideways.`,
        `Which way did ${team}'s passes go?`,
        sources, this._judgment(),
        [
          { id: "top", t: `${top.passes} of ${total} passes went ${this._directionWord(top.direction)}`, key: true, why: "The biggest direction is the shape of the team's passing in this file." },
          { id: "second", t: `${second.passes} went ${this._directionWord(second.direction)}`, key: true, why: "The second direction is the contrast — a majority needs something to beat." },
          { id: "trim", t: "This file is a sample, so the split is the sample's, not the match's", key: true, why: "A trimmed file keeps only some passes. Never present a sample split as a match split." },
        ],
        [
          { id: "read", t: `Mostly ${this._directionWord(top.direction)} — ${top.passes} of ${total} passes.`, v: "strong", why: `${top.passes} of ${total} passes went ${this._directionWord(top.direction)} — more than half. That is the direction of the play.`, cost: "None — this is what the numbers say." },
          { id: "alt1", t: `Mostly ${this._directionWord(second.direction)} — ${second.passes} of ${total} passes.`, v: "risky", why: `Only ${second.passes} of ${total} went ${this._directionWord(second.direction)}. Count the directions before you name one.`, cost: "You would set up against the wrong direction." },
          { id: "alt2", t: `Mostly ${this._directionWord(third.direction)} — ${third.passes} of ${total} passes.`, v: "risky", why: `Only ${third.passes} of ${total} went ${this._directionWord(third.direction)}. Count the directions before you name one.`, cost: "You would set up against the wrong direction." },
        ],
        `Say the split from memory: ${count("backward")} backwards, ${count("forward")} forwards, ${count("lateral")} sideways.`
      ));
    }

    return out;
  },
};
