/* VAEP-style action valuation for arbitrary imported matches — JS mirror of
   VaepModel.java (state-of-art lane D, 22 Dec 2026). Identical conversion,
   coefficients and formulas; if one side changes, change both, and the
   shared known-answer tests (tests/vaep-model.test.js /
   VaepModelTest.java) must still agree.

   What already existed: ActionValues.java reads VAEP values computed OFF
   the phone by tools/vaep/compute_vaep_xt.py (socceraction SPADL +
   XGBoost, trained on the full 2018 World Cup) for ONE shipped match
   (8658, France v Croatia) plus a trimmed sample. No imported match could
   be valued in-app. This module values any match already in Trequo's
   unified event format (StatsBombStore.Event in Java; the same field
   names as plain objects here — WyscoutAdapter already converts Wyscout
   into that format, so both sources work).

   Method (Decroos et al., VAEP): every on-ball action becomes a
   SPADL-like action; a game state is summarised by the action that just
   happened (plus where the previous same-team action ended). Two
   transparent logistic models estimate, from the acting team's point of
   view, P(score within the next K=10 actions) and P(concede within the
   next K=10 actions) after the action. Then
     offensive = P_score(after)   - P_score(before)
     defensive = P_concede(before) - P_concede(after)
     total     = offensive + defensive
   where "before" is the previous action's state, sign-flipped when
   possession changed team, and a stated kick-off baseline at a period
   start. This is VAEP-STYLE, not the reference implementation: the
   state is one action deep (reference: three), features are hand-picked
   and few, and there is no gradient boosting.

   Calibration: coefficients FITTED on StatsBomb Open Data, 422
   matches / 7 groups (WC 2018 + WC 2022, Euro 2020 + Euro 2024,
   WWC 2023, La Liga + Premier League 2015/16 every-6th samples;
   956,489 converted actions), pooled refit 23 Dec 2026 with
   leave-one-group-out grouped holdout
   (docs/vaep-transfer-validation-2026-12-23.md). History: the first
   fitted vector was WC 2018 only (64 matches, 22 Dec 2026,
   docs/vaep-xt-calibration-2026-12-22.md). Still VAEP-STYLE:
   one-action state, 20 features, event data only, senior elite
   StatsBomb-provider data only (cross-provider/youth unvalidated) —
   not the shipped XGBoost VAEP for match 8658 and not a professional
   calibration. Every headline, guided text and CSV row carries the
   FITTED label. Refuses below MIN_ACTIONS converted actions, below
   MIN_COVERAGE, or when the events do not name exactly two teams.

   Coordinates: input is the app frame, 120x80, attacking right for the
   acting team (StatsBomb convention; WyscoutAdapter converts into it).
   SPADL-like actions also expose metres on 105x68 (x*105/120, y*68/80).
   A shot's state location is its START (where it was taken), never the
   goal-mouth end point some converters store. Pure logic, no DOM. */

const VaepModel = {
  VERSION: 1,
  K_ACTIONS: 10,
  MIN_ACTIONS: 50,
  MIN_COVERAGE: 0.6,
  THIN_PLAYER_ACTIONS: 30,
  LABEL_EN: "FITTED (StatsBomb open data, 422 matches / 7 groups, grouped holdout-checked)",
  LABEL_DE: "ANGEPASST (StatsBomb-Open-Data, 422 Spiele / 7 Gruppen, gruppenweise an zurückgehaltenen Spielen geprüft)",

  /* Logistic coefficients FITTED on StatsBomb open data, 422 matches /
     7 groups, grouped holdout-checked 23 Dec 2026
     (docs/vaep-transfer-validation-2026-12-23.md).
     result:goal / result:own_goal are the fixed definitional offsets
     (inclusive label window), not fitted. type:shot and
     result:shot_no_goal are collinear by construction and must be read
     as a pair (concede: 9.8442 - 5.7481 after a missed shot). */
  SCORE: {
    intercept: -6.4403, endX: 3.0210, centrality: 1.9192,
    setPiece: -0.1894, underPressure: -0.0696, prevSameTeamEndX: -0.2447,
    type: { pass: 0.0, carry: 0.0244, dribble: 0.7374, shot: 3.4003,
      defensive: -0.1834, clearance: 0.5365, foul: -1.6111, foul_won: 1.1200,
      goalkeeper: 3.1968, other: 0.4659 },
    result: { success: 0.0, fail: -1.7654, goal: 5.00, own_goal: -2.00,
      shot_no_goal: -4.1462, offside: -3.1174 },
  },
  CONCEDE: {
    intercept: -8.6912, endX: -1.9450, centrality: 1.4924,
    setPiece: 0.0936, underPressure: 0.2554, prevSameTeamEndX: -0.6406,
    type: { pass: 0.0, carry: -0.0555, dribble: 0.6629, shot: 9.8442,
      defensive: 1.6937, clearance: 1.3392, foul: 2.3264, foul_won: -0.4861,
      goalkeeper: 1.6593, other: 1.2653 },
    result: { success: 0.0, fail: 1.5125, goal: -3.20, own_goal: 5.00,
      shot_no_goal: -5.7481, offside: 2.2953 },
  },

  /* Event types with no on-ball action in SPADL: excluded from the
     coverage denominator, counted, never valued. Pressure and
     Dribbled Past are off-ball; Ball Receipt* is the receiving half of
     a pass SPADL already counted. */
  EXCLUDED_TYPES: new Set([
    "Starting XI", "Half Start", "Half End", "Half Time", "Camera On",
    "Camera Off", "Camera off", "Substitution", "Tactical Shift",
    "Player On", "Player Off", "Bad Behaviour", "Referee Ball-Drop",
    "Pressure", "Ball Receipt*", "Dribbled Past", "Card",
  ]),

  _clean(s, fallback) {
    return typeof s === "string" && s.trim() ? s.trim() : fallback;
  },
  _onPitch(x, y) {
    return Number.isFinite(x) && Number.isFinite(y)
      && x >= 0 && x <= 120 && y >= 0 && y <= 80;
  },
  _invalidNoteEn(r) {
    return r.skippedInvalidLocation > 0
      ? ` ${r.skippedInvalidLocation} event(s) carried an off-pitch/invalid location and were skipped, never clamped onto the pitch.`
      : "";
  },
  _invalidNoteDe(r) {
    return r.skippedInvalidLocation > 0
      ? ` ${r.skippedInvalidLocation} Ereignis(se) trugen einen Ort außerhalb des Spielfelds/ungültig und wurden übersprungen, nie aufs Spielfeld geklemmt.`
      : "";
  },
  _sigmoid(z) { return 1 / (1 + Math.exp(-z)); },
  _num(v) { return Number.isFinite(v) ? (v >= 0 ? "+" : "") + v.toFixed(3) : "—"; },

  /* One SPADL-like action type/result from a unified event, or null when
     the type is excluded/unknown. Outcome vocabulary is StatsBomb's;
     WyscoutAdapter already maps its tags onto the same words. */
  _classify(type, outcome) {
    const o = outcome || "";
    if (o === "Own Goal" && type !== "Shot") {
      // e.g. a headed clearance into the own net, however coded.
      const t = { Pass: "pass", Clearance: "clearance", Duel: "defensive",
        "Ball Recovery": "defensive", Interception: "defensive" }[type];
      if (t) return [t, "own_goal"];
    }
    switch (type) {
      case "Pass":
        if (o === "Pass Offside") return ["pass", "offside"];
        if (o === "Incomplete" || o === "Out" || o === "Unknown") return ["pass", "fail"];
        return ["pass", "success"]; // no outcome recorded = completed
      case "Carry": return ["carry", "success"];
      case "Dribble": return ["dribble", o === "Incomplete" ? "fail" : "success"];
      case "Shot":
        if (o === "Goal") return ["shot", "goal"];
        if (o === "Own Goal") return ["shot", "own_goal"];
        return ["shot", "shot_no_goal"];
      case "Ball Recovery":
        return ["defensive", o === "Incomplete" ? "fail" : "success"];
      case "Interception":
        return ["defensive", (o === "Lost" || o === "Lost In Play") ? "fail" : "success"];
      case "Block": return ["defensive", "success"];
      case "Duel": case "50/50":
        return ["defensive", o === "Lost" ? "fail" : "success"];
      case "Clearance": return ["clearance", "success"];
      case "Foul Committed": return ["foul", "fail"];
      case "Foul Won": return ["foul_won", "success"];
      case "Goal Keeper":
        return ["goalkeeper",
          (o === "Goal Conceded" || o === "Touched Out" || o === "Punched Out")
            ? "fail" : "success"];
      case "Miscontrol": case "Dispossessed": case "Error":
        return ["other", "fail"];
      case "Shield": return ["other", "success"];
      case "Own Goal Against": return ["other", "own_goal"];
      default: return null;
    }
  },

  /* Convert unified events (chronological order — caller guarantees it,
     conversion preserves it) to SPADL-like actions + honest counts. */
  convert(events) {
    const list = Array.isArray(events) ? events : [];
    const actions = [];
    let excluded = 0, skippedNoLocation = 0, skippedInvalidLocation = 0,
      skippedUnknown = 0, skippedNoTeam = 0;
    for (const e of list) {
      if (!e || this.EXCLUDED_TYPES.has(e.type)) { excluded++; continue; }
      const cls = this._classify(e.type, e.outcome);
      if (!cls) { skippedUnknown++; continue; }
      const team = this._clean(e.team, "");
      if (!team) { skippedNoTeam++; continue; }
      if (!Number.isFinite(e.x) || !Number.isFinite(e.y)) { skippedNoLocation++; continue; }
      // Off-pitch is invalid data, not a touchline/corner action:
      // clamping (200,-10) to (120,0) would invent the most valuable
      // state on the pitch. Skip and count it (Java VaepModel parity).
      // A present but invalid/incomplete end pair is likewise unknown,
      // never silently the start; only a wholly absent end keeps the
      // end=start convention, and a shot's end is its start.
      if (!this._onPitch(e.x, e.y)) { skippedInvalidLocation++; continue; }
      const startX = e.x;
      const startY = e.y;
      const isShot = cls[0] === "shot";
      let endX = startX, endY = startY;
      if (!isShot && (e.endX != null || e.endY != null)) {
        if (!this._onPitch(e.endX, e.endY)) { skippedInvalidLocation++; continue; }
        endX = e.endX; endY = e.endY;
      }
      const pattern = e.playPattern || "";
      actions.push({
        index: actions.length,
        eventId: this._clean(e.id, ""),
        period: Number.isFinite(e.period) ? e.period : 1,
        minute: Number.isFinite(e.minute) ? e.minute : 0,
        second: Number.isFinite(e.second) ? e.second : 0,
        team,
        player: this._clean(e.player, "(unnamed)"),
        sourceType: e.type,
        type: cls[0],
        result: cls[1],
        startX, startY, endX, endY,
        startXm: startX * 105 / 120, startYm: startY * 68 / 80,
        endXm: endX * 105 / 120, endYm: endY * 68 / 80,
        setPiece: pattern === "From Corner" || pattern === "From Free Kick"
          || e.passType === "Corner" || e.passType === "Free Kick",
        underPressure: e.underPressure === true,
        pScore: NaN, pConcede: NaN, offensive: NaN, defensive: NaN, total: NaN,
      });
    }
    const supplied = list.length;
    const eligible = supplied - excluded;
    return {
      actions, supplied, excluded, eligible,
      converted: actions.length,
      skippedNoLocation, skippedInvalidLocation, skippedUnknown, skippedNoTeam,
      coverage: eligible > 0 ? actions.length / eligible : 0,
    };
  },

  _logit(coef, a, prev) {
    const endXNorm = (a.endX - 60) / 60;
    const centrality = 1 - Math.abs(a.endY - 40) / 40;
    let z = coef.intercept
      + coef.endX * endXNorm
      + coef.centrality * centrality
      + coef.type[a.type]
      + coef.result[a.result];
    if (a.setPiece) z += coef.setPiece;
    if (a.underPressure) z += coef.underPressure;
    if (prev && prev.team === a.team && prev.period === a.period) {
      z += coef.prevSameTeamEndX * ((prev.endX - 60) / 60);
    }
    return z;
  },
  /* P(acting team scores / concedes within next K actions | after a). */
  pScore(a, prev) { return this._sigmoid(this._logit(this.SCORE, a, prev)); },
  pConcede(a, prev) { return this._sigmoid(this._logit(this.CONCEDE, a, prev)); },

  /* Kick-off baseline: a successful pass at the centre spot. The state
     "before" the first action of a period, from that team's view. */
  _baseline(coef) {
    const kickoff = { type: "pass", result: "success", startX: 60, startY: 40,
      endX: 60, endY: 40, setPiece: false, underPressure: false,
      team: "", period: 0 };
    const score = coef && coef.score ? coef.score : this.SCORE;
    const concede = coef && coef.concede ? coef.concede : this.CONCEDE;
    return { pScore: this._sigmoid(this._logit(score, kickoff, null)),
             pConcede: this._sigmoid(this._logit(concede, kickoff, null)) };
  },

  /* opts: {events, matchLabel, sourceLabel, contiguous, coef} —
     contiguous false for a trimmed/sample event list (states then jump
     between non-adjacent actions; labelled approximate, like
     ActionValues). coef {score, concede} in SCORE/CONCEDE shape comes
     from VaepFitting adoption only; the label follows the coefficients
     actually used. */
  value(opts) {
    const o = opts || {};
    const matchLabel = this._clean(o.matchLabel, "Imported match");
    const sourceLabel = this._clean(o.sourceLabel, "imported events");
    const contiguous = o.contiguous !== false;
    const coefSupplied = !!(o.coef && (o.coef.score || o.coef.concede));
    const finiteCoef = (coef) => !!coef
      && ["intercept", "endX", "centrality", "setPiece", "underPressure",
        "prevSameTeamEndX"].every((k) => Number.isFinite(coef[k]))
      && !!coef.type && Object.values(coef.type).every(Number.isFinite)
      && !!coef.result && Object.values(coef.result).every(Number.isFinite);
    const fitted = !!(o.coef && finiteCoef(o.coef.score)
      && finiteCoef(o.coef.concede));
    const scoreCoef = fitted ? o.coef.score : this.SCORE;
    const concedeCoef = fitted ? o.coef.concede : this.CONCEDE;
    const c = this.convert(o.events);
    const teams = [...new Set(c.actions.map((a) => a.team))];
    const base = {
      matchLabel, sourceLabel, contiguous,
      supplied: c.supplied, excluded: c.excluded, eligible: c.eligible,
      converted: c.converted, coverage: c.coverage,
      skippedNoLocation: c.skippedNoLocation,
      skippedInvalidLocation: c.skippedInvalidLocation,
      skippedUnknown: c.skippedUnknown, skippedNoTeam: c.skippedNoTeam,
      teams, kActions: this.K_ACTIONS, fitted,
      labelEn: fitted ? "FITTED ON-DEVICE (holdout-checked, local pool)"
        : this.LABEL_EN,
      labelDe: fitted
        ? "AUF DEM GERÄT ANGEPASST (an zurückgehaltenen Spielen geprüft, lokaler Pool)"
        : this.LABEL_DE,
      calibrationCsv: fitted ? "FITTED_ON_DEVICE_HOLDOUT_CHECKED"
        : "FITTED_STATSBOMB422_GROUPED_HOLDOUT_CHECKED",
      actions: [], players: [], teamTotals: [], topActions: [], bottomActions: [],
    };
    const refuse = (reasonEn, reasonDe) =>
      Object.assign(base, { valid: false, reasonEn, reasonDe });
    if (c.converted < this.MIN_ACTIONS) {
      return refuse(
        `Not valued: only ${c.converted} convertible on-ball actions (need at least ${this.MIN_ACTIONS}). A handful of actions cannot carry a VAEP read.`,
        `Nicht bewertet: nur ${c.converted} umwandelbare Aktionen am Ball (mindestens ${this.MIN_ACTIONS} nötig). Wenige Aktionen tragen keine VAEP-Auswertung.`);
    }
    if (c.coverage < this.MIN_COVERAGE) {
      return refuse(
        `Not valued: only ${Math.round(c.coverage * 100)}% of eligible events converted (need ${Math.round(this.MIN_COVERAGE * 100)}%). The missing events would silently move every value.`,
        `Nicht bewertet: nur ${Math.round(c.coverage * 100)}% der geeigneten Ereignisse umgewandelt (nötig: ${Math.round(this.MIN_COVERAGE * 100)}%). Die fehlenden Ereignisse würden jeden Wert still verschieben.`);
    }
    if (coefSupplied && !fitted) {
      return refuse(
        "Not valued: supplied refit coefficients are malformed (need finite values for every term, both heads). Refusing rather than labelling them fitted or emitting NaN probabilities.",
        "Nicht bewertet: Die gelieferten Refit-Koeffizienten sind fehlerhaft (endliche Werte für jeden Term, beide Köpfe, nötig). Abgelehnt, statt sie als angepasst zu beschriften oder NaN-Wahrscheinlichkeiten auszugeben.");
    }
    if (teams.length !== 2) {
      return refuse(
        `Not valued: events name ${teams.length} team(s), VAEP needs exactly two — conceding is defined against an opponent.`,
        `Nicht bewertet: Ereignisse nennen ${teams.length} Team(s), VAEP braucht genau zwei — Gegentore sind gegen einen Gegner definiert.`);
    }

    const baseline = this._baseline(o.coef);
    const actions = c.actions;
    for (let i = 0; i < actions.length; i++) {
      const a = actions[i];
      const prev = i > 0 ? actions[i - 1] : null;
      a.pScore = this._sigmoid(this._logit(scoreCoef, a, prev));
      a.pConcede = this._sigmoid(this._logit(concedeCoef, a, prev));
      let beforeScore, beforeConcede;
      if (!prev || prev.period !== a.period
          || prev.result === "goal" || prev.result === "own_goal") {
        // Period start or restart after a goal: the goal probability
        // must not leak into the next action via the perspective flip.
        beforeScore = baseline.pScore;
        beforeConcede = baseline.pConcede;
      } else if (prev.team === a.team) {
        beforeScore = prev.pScore;
        beforeConcede = prev.pConcede;
      } else {
        // Perspective flip: prev team's concede risk was this team's
        // scoring chance, and vice versa.
        beforeScore = prev.pConcede;
        beforeConcede = prev.pScore;
      }
      a.offensive = a.pScore - beforeScore;
      a.defensive = beforeConcede - a.pConcede;
      a.total = a.offensive + a.defensive;
    }

    const aggregate = (keyOf) => {
      const byKey = new Map();
      for (const a of actions) {
        const named = keyOf(a);
        const key = named.team + "\u0000" + named.label;
        if (!byKey.has(key)) {
          byKey.set(key, { label: named.label, team: named.team, actions: 0,
            offensive: 0, defensive: 0, total: 0 });
        }
        const g = byKey.get(key);
        g.actions++; g.offensive += a.offensive;
        g.defensive += a.defensive; g.total += a.total;
      }
      return [...byKey.values()]
        .map((g) => Object.assign(g, {
          perAction: g.actions ? g.total / g.actions : 0,
          thin: g.actions < this.THIN_PLAYER_ACTIONS,
        }))
        .sort((x, y) => y.total - x.total || y.actions - x.actions
          || x.label.localeCompare(y.label));
    };
    const players = aggregate((a) => ({ label: a.player, team: a.team }));
    // Same player name on both teams stays two rows (key includes team).
    const teamTotals = aggregate((a) => ({ label: a.team, team: a.team }));
    const byTotal = [...actions].sort((x, y) => y.total - x.total || x.index - y.index);

    return Object.assign(base, {
      valid: true, reasonEn: "", reasonDe: "",
      actions, players, teamTotals,
      topActions: byTotal.slice(0, 10),
      bottomActions: byTotal.slice(-5).reverse(),
    });
  },

  actionLabel(a) {
    return `${a.minute}' ${a.player} (${a.team}), ${a.type.replace("_", " ")}`;
  },

  band(total) {
    if (total >= 1.0) return "strongly positive";
    if (total >= 0.25) return "positive";
    if (total > -0.25) return "near zero";
    if (total > -1.0) return "negative";
    return "strongly negative";
  },
  bandDe(total) {
    if (total >= 1.0) return "stark positiv";
    if (total >= 0.25) return "positiv";
    if (total > -0.25) return "nahe null";
    if (total > -1.0) return "negativ";
    return "stark negativ";
  },
  headlineEn(r) {
    if (!r.valid) return r.reasonEn + this._invalidNoteEn(r);
    const t = r.teamTotals.map((g) => `${g.label} ${this.band(g.total)}`).join(" · ");
    return `${r.matchLabel}: VAEP-style total ${t} (ordinal band only — one match is a thin sample; n=${r.converted} actions, coverage ${Math.round(r.coverage * 100)}%, next-${r.kActions}-actions window, ${r.labelEn}${r.contiguous ? "" : ", approximate: non-contiguous sample"}).${this._invalidNoteEn(r)}`;
  },
  headlineDe(r) {
    if (!r.valid) return r.reasonDe + this._invalidNoteDe(r);
    const t = r.teamTotals.map((g) => `${g.label} ${this.bandDe(g.total)}`).join(" · ");
    return `${r.matchLabel}: VAEP-artige Summe ${t} (nur Rangband, keine Dezimal-Rangliste; n=${r.converted} Aktionen, Abdeckung ${Math.round(r.coverage * 100)}%, Fenster: nächste ${r.kActions} Aktionen, ${r.labelDe}${r.contiguous ? "" : ", näherungsweise: nicht zusammenhängende Stichprobe"}).${this._invalidNoteDe(r)}`;
  },
  guidedEn(r) {
    if (!r.valid) return [r.reasonEn + this._invalidNoteEn(r),
      "It does not prove any player was good or bad — there is not enough convertible event data to value actions yet.",
      "Next check: import the full match events (StatsBomb or Wyscout) and value again."];
    const top = r.players[0];
    const best = r.topActions[0];
    return [
      `Means: each action is credited with how much it moved the chance of scoring minus conceding within the next ${r.kActions} actions. ${top.label} (${top.team}) leads (${this.band(top.total)}, ordinal only) over ${top.actions} actions${top.thin ? " (thin — under " + this.THIN_PLAYER_ACTIONS + " actions, read with care)" : ""}; the single biggest action was ${this.actionLabel(best)} (${this.band(best.total)}, ordinal only). Source: ${r.sourceLabel}, coverage ${Math.round(r.coverage * 100)}% of eligible events.${this._invalidNoteEn(r)}`,
      r.fitted
        ? `Does not prove: professional-grade value. Coefficients were fitted on this device's imported pool and beat the shipped StatsBomb-fitted model on held-out matches (see the fitting reading for counts and intervals); that is a local fit, not the shipped XGBoost VAEP for match 8658 and not a professional calibration. Off-ball work, positioning and tracking value are invisible here, and one match is a thin sample for ranking players.`
        : `Does not prove: professional-grade value. Coefficients are ${r.labelEn} — fitted on StatsBomb open data (422 matches / 7 groups: WC 2018+2022, Euro 2020+2024, WWC 2023, La Liga + Premier League 2015/16 samples; event data, one-action state, grouped holdout-checked); other leagues, levels (incl. youth) and eras may differ, and the shipped XGBoost VAEP for match 8658 remains the richer reference. Off-ball work, positioning and tracking value are invisible here, and one match is a thin sample for ranking players.`,
      "Next check: the top and bottom actions on video, the same players over several matches, and xT/xG alongside before acting on any ranking."];
  },
  guidedDe(r) {
    if (!r.valid) return [r.reasonDe + this._invalidNoteDe(r),
      "Das beweist weder gute noch schlechte Leistung — es gibt noch nicht genug umwandelbare Ereignisdaten, um Aktionen zu bewerten.",
      "Nächste Prüfung: die vollständigen Spielereignisse importieren (StatsBomb oder Wyscout) und erneut bewerten."];
    const top = r.players[0];
    const best = r.topActions[0];
    return [
      `Bedeutung: Jede Aktion erhält gutgeschrieben, wie stark sie die Chance auf ein Tor minus Gegentor innerhalb der nächsten ${r.kActions} Aktionen verschoben hat. ${top.label} (${top.team}) führt (${this.bandDe(top.total)}, nur Rangband) über ${top.actions} Aktionen${top.thin ? " (dünn — unter " + this.THIN_PLAYER_ACTIONS + " Aktionen, vorsichtig lesen)" : ""}; die größte Einzelaktion war ${this.actionLabel(best)} (${this.bandDe(best.total)}, nur Rangband). Quelle: ${r.sourceLabel}, Abdeckung ${Math.round(r.coverage * 100)}% der geeigneten Ereignisse.${this._invalidNoteDe(r)}`,
      r.fitted
        ? `Beweist nicht: Wert auf Profi-Niveau. Die Koeffizienten wurden auf dem importierten Pool dieses Geräts angepasst und schlugen das mitgelieferte, an der WM 2018 angepasste Modell an zurückgehaltenen Spielen (Zahlen und Intervalle in der Anpassungs-Lesart); das ist eine lokale Anpassung, nicht das mitgelieferte XGBoost-VAEP für Spiel 8658 und keine Profi-Kalibrierung. Arbeit ohne Ball, Positionierung und Tracking-Wert sind hier unsichtbar, und ein Spiel ist eine dünne Stichprobe für Spieler-Ranglisten.`
        : `Beweist nicht: Wert auf Profi-Niveau. Die Koeffizienten sind ${r.labelDe} — nur an der WM 2018 angepasst (64 Spiele, Ereignisdaten, Ein-Aktionen-Zustand); andere Ligen, Niveaus und Epochen können abweichen, und das mitgelieferte XGBoost-VAEP für Spiel 8658 bleibt die reichhaltigere Referenz. Arbeit ohne Ball, Positionierung und Tracking-Wert sind hier unsichtbar, und ein Spiel ist eine dünne Stichprobe für Spieler-Ranglisten.`,
      "Nächste Prüfung: die besten und schlechtesten Aktionen im Video, dieselben Spieler über mehrere Spiele sowie xT/xG daneben, bevor aus einer Rangliste gehandelt wird."];
  },
  csvRows(r) {
    const csv = (s) => '"' + String(s == null ? "" : s).replace(/"/g, '""') + '"';
    const head = "player,team,actions,vaep_offensive,vaep_defensive,vaep_total,vaep_per_action,calibration,match,source";
    if (!r.valid) return [head];
    return [head, ...r.players.map((g) => [
      csv(g.label), csv(g.team), String(g.actions),
      g.offensive.toFixed(4), g.defensive.toFixed(4), g.total.toFixed(4),
      g.perAction.toFixed(4), r.calibrationCsv || "FITTED_STATSBOMB422_GROUPED_HOLDOUT_CHECKED",
      csv(r.matchLabel), csv(r.sourceLabel)].join(","))];
  },
};
