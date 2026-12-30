/* Expected assists (xA) and xG + xA (xAG) from key-pass linkage — JS
   mirror of ExpectedAssists.java (state-of-art lane C, 22 Dec 2026).
   Identical formulas and shared known-answer tests; if one side changes,
   change both.

   Why: Trequo had provider xG, xT, VAEP sample values and cohort
   benchmarking, but no expected-assists read, and neither parser kept
   StatsBomb shot.key_pass_id — the id of the pass that created the shot.
   This module computes xA only from that explicit linkage. It never
   pairs a pass with a shot by order, proximity or the pass.shot_assist
   flag alone; where linkage is absent (Wyscout imports, trimmed samples
   whose key passes were cut) the result is an honest refusal with the
   counts, EN + DE.

   Definition: player xA = sum of provider xG of shots whose key_pass_id
   resolves to a pass by that player (StatsBomb/FBref "xG of shots
   assisted"). NOT Opta-style pass-level xA — a pass creating no shot
   earns 0 here. Player xAG = own xG + xA; team xAG double-counts
   assisted shots, read team xG and xA separately. Coverage is counted,
   never zeroed: no-key-pass, unresolved-link and linked-but-no-xG shots
   are separate buckets. Provider xG present but unusable (non-finite or
   outside [0,1]) is counted as unknown (invalidXg), never clamped to
   0 or 1; a recorded 0.00 stays usable. Linkage coverage = resolved /
   shots carrying a
   key-pass id, feeding the same grade thresholds as AnalysisConfidence.
   Intervals: approx. 95% count range, mean = sum, variance = sum
   p(1-p), independent shots — finishing variance, not provider-model
   uncertainty. Anomalies (self-link, cross-team link, link to a
   non-pass, duplicate ids) are excluded and counted.

   Limits: no minutes taken, so no per-90 — rank xAG via
   BenchmarkDistribution with minutes as exposure. Players keyed by
   team + name. Set-piece/open-play not split in v1. Event data only.
   Pure logic, no DOM, no network.

   Input: normalized events ({id,type,team,player,xg,keyPassId,outcome})
   or raw StatsBomb events (type/team/player as {id,name}, shot.
   statsbomb_xg, shot.key_pass_id, shot.outcome.name) — both accepted so
   the engine works on a raw file before the parser keeps keyPassId. */

const ExpectedAssists = {
  VERSION: 1,

  _clean(s) {
    return typeof s === "string" ? s.trim() : "";
  },
  _name(v) {
    if (typeof v === "string") return v.trim();
    if (v && typeof v === "object" && typeof v.name === "string") return v.name.trim();
    return "";
  },
  _num(v) {
    return Number.isFinite(v) ? v.toFixed(2) : "—";
  },
  _pct(v) {
    return Number.isFinite(v) ? Math.round(Math.max(0, Math.min(1, v)) * 100) + "%" : "unknown";
  },
  _grade(n, coverage) {
    if (n <= 0 || coverage <= 0) return "insufficient";
    const byN = n < 10 ? 1 : n < 30 ? 2 : n < 100 ? 3 : 4;
    const cap = !Number.isFinite(coverage) ? 3
      : coverage < 0.5 ? 1 : coverage < 0.8 ? 2 : coverage < 0.95 ? 3 : 4;
    return ["insufficient", "very low", "low", "moderate", "high"][Math.min(byN, cap)];
  },
  /* AnalysisConfidence.xgSum mirror: approx. 95% count range. */
  _xgSum(values) {
    let sum = 0;
    let variance = 0;
    let shots = 0;
    for (const v of values) {
      // Usable only: unusable values are excluded, never clamped.
      if (!Number.isFinite(v) || v < 0 || v > 1) continue;
      shots++;
      sum += v;
      variance += v * (1 - v);
    }
    const sd = Math.sqrt(variance);
    return {
      sum,
      low: Math.max(0, sum - 1.959963984540054 * sd),
      high: Math.min(shots, sum + 1.959963984540054 * sd),
    };
  },
  _invalidNoteEn(r) {
    return !r.invalidXg ? "" : ` ${r.invalidXg} shot(s) carried unusable provider xG (outside [0,1] or non-finite) and count as unknown, never clamped.`;
  },
  _invalidNoteDe(r) {
    return !r.invalidXg ? "" : ` ${r.invalidXg} Schuss/Schüsse trugen unverwertbares Anbieter-xG (außerhalb [0,1] oder nicht endlich) und zählen als unbekannt, nie geklemmt.`;
  },
  _normalize(raw) {
    if (!raw || typeof raw !== "object" || Array.isArray(raw)) return null;
    const shot = raw.shot && typeof raw.shot === "object" ? raw.shot : null;
    const rawXg = shot ? shot.statsbomb_xg : raw.xg;
    const usableXg = Number.isFinite(rawXg) && rawXg >= 0 && rawXg <= 1;
    return {
      id: this._clean(raw.id),
      type: this._name(raw.type),
      team: this._name(raw.team),
      player: this._name(raw.player),
      xg: usableXg ? rawXg : null,
      xgInvalid: rawXg !== null && rawXg !== undefined && !usableXg,
      keyPassId: this._clean(shot && typeof shot.key_pass_id === "string"
        ? shot.key_pass_id : raw.keyPassId),
      outcome: shot ? this._name(shot.outcome) : this._clean(raw.outcome),
    };
  },

  /* events: one match, or several concatenated (ids must stay unique). */
  compute(events) {
    const byId = new Map();
    const shots = [];
    let duplicateIds = 0;
    for (const raw of Array.isArray(events) ? events : []) {
      const e = this._normalize(raw);
      if (!e) continue;
      if (e.id) {
        if (byId.has(e.id)) { duplicateIds++; continue; }
        byId.set(e.id, e);
      }
      if (e.type === "Shot") shots.push(e);
    }

    const players = new Map();
    const teams = new Map();
    const acc = (player, team) => {
      const key = team + "\u0000" + player;
      if (!players.has(key)) {
        players.set(key, { player, team, shots: 0, goals: 0, keyPasses: 0,
          assists: 0, ownXg: [], creditedXg: [] });
      }
      return players.get(key);
    };
    const teamAcc = (team) => {
      if (!teams.has(team)) {
        teams.set(team, { team, shots: 0, goals: 0, credited: 0, noKeyPass: 0,
          unresolved: 0, xg: 0, xa: 0, unassistedXg: 0, unresolvedXg: 0 });
      }
      return teams.get(team);
    };

    let shotsWithXg = 0, shotsWithKeyPassId = 0, resolved = 0, credited = 0;
    let unresolved = 0, noKeyPass = 0, linkedNoXg = 0, selfLinked = 0;
    let crossTeam = 0, nonPassLink = 0, invalidXg = 0;
    let totalXg = 0, creditedXa = 0, unassistedXg = 0, unresolvedXg = 0, anomalyXg = 0;

    for (const shot of shots) {
      const shooter = acc(shot.player, shot.team);
      const team = teamAcc(shot.team);
      shooter.shots++;
      team.shots++;
      if (shot.xgInvalid) invalidXg++;
      const goal = shot.outcome === "Goal";
      if (goal) { shooter.goals++; team.goals++; }
      if (shot.xg !== null) {
        shotsWithXg++;
        totalXg += shot.xg;
        team.xg += shot.xg;
        shooter.ownXg.push(shot.xg);
      }
      if (!shot.keyPassId) {
        noKeyPass++;
        team.noKeyPass++;
        if (shot.xg !== null) { unassistedXg += shot.xg; team.unassistedXg += shot.xg; }
        continue;
      }
      shotsWithKeyPassId++;
      const keyPass = byId.get(shot.keyPassId);
      if (!keyPass) {
        unresolved++;
        team.unresolved++;
        if (shot.xg !== null) { unresolvedXg += shot.xg; team.unresolvedXg += shot.xg; }
        continue;
      }
      if (keyPass.type !== "Pass") {
        nonPassLink++;
        if (shot.xg !== null) anomalyXg += shot.xg;
        continue;
      }
      if (keyPass.team !== shot.team) {
        crossTeam++;
        if (shot.xg !== null) anomalyXg += shot.xg;
        continue;
      }
      if (shot.player && keyPass.player === shot.player) {
        selfLinked++;
        if (shot.xg !== null) anomalyXg += shot.xg;
        continue;
      }
      resolved++;
      if (shot.xg === null) { linkedNoXg++; continue; }
      credited++;
      creditedXa += shot.xg;
      team.credited++;
      team.xa += shot.xg;
      const creator = acc(keyPass.player, keyPass.team);
      creator.keyPasses++;
      if (goal) creator.assists++;
      creator.creditedXg.push(shot.xg);
    }

    const linkageCoverage = shotsWithKeyPassId === 0 ? NaN : resolved / shotsWithKeyPassId;
    const playerLines = [...players.values()].map((a) => {
      const own = this._xgSum(a.ownXg);
      const xa = this._xgSum(a.creditedXg);
      const xag = this._xgSum(a.ownXg.concat(a.creditedXg));
      return {
        player: a.player, team: a.team, shots: a.shots, goals: a.goals,
        xg: own.sum, keyPasses: a.keyPasses, assists: a.assists,
        xa: xa.sum, xag: own.sum + xa.sum,
        xaLow: xa.low, xaHigh: xa.high, xagLow: xag.low, xagHigh: xag.high,
        gradeLabel: this._grade(a.keyPasses, linkageCoverage),
      };
    }).sort((a, b) => b.xag - a.xag || b.xa - a.xa || b.xg - a.xg
      || (a.player < b.player ? -1 : a.player > b.player ? 1 : 0)
      || (a.team < b.team ? -1 : a.team > b.team ? 1 : 0));
    const teamLines = [...teams.values()].map((t) => ({
      team: t.team, shots: t.shots, goals: t.goals, xg: t.xg,
      credited: t.credited, noKeyPass: t.noKeyPass, unresolved: t.unresolved,
      xa: t.xa, xag: t.xg + t.xa,
      unassistedXg: t.unassistedXg, unresolvedXg: t.unresolvedXg,
    })).sort((a, b) => b.xa - a.xa || (a.team < b.team ? -1 : a.team > b.team ? 1 : 0));

    const valid = credited > 0;
    let reasonEn = "";
    let reasonDe = "";
    if (!valid) {
      if (shots.length === 0) {
        reasonEn = "xA not read: no shots in this data (n=0), so there is no chance creation to attribute.";
        reasonDe = "xA nicht gelesen: keine Schüsse in diesen Daten (n=0), also keine zuordenbare Chancenkreation.";
      } else if (shotsWithKeyPassId === 0) {
        reasonEn = `xA not read: none of the ${shots.length} shots records a key-pass link (key_pass_id), so creators cannot be attributed from this source. The ${shots.length} shots (${this._num(totalXg)} xG) are counted, not zeroed.`;
        reasonDe = `xA nicht gelesen: keiner der ${shots.length} Schüsse erfasst eine Schlüsselpass-Verknüpfung (key_pass_id), also lassen sich Vorbereiter aus dieser Quelle nicht zuordnen. Die ${shots.length} Schüsse (${this._num(totalXg)} xG) werden gezählt, nicht genullt.`;
      } else if (resolved === 0) {
        reasonEn = `xA not read: ${shotsWithKeyPassId} of ${shots.length} shots carry a key-pass link but none resolves in this file (${unresolved} unresolved, ${this._num(unresolvedXg)} xG unattributed) — the key passes themselves are missing, as in a trimmed sample. Nothing is credited on a guess.`;
        reasonDe = `xA nicht gelesen: ${shotsWithKeyPassId} von ${shots.length} Schüssen tragen eine Schlüsselpass-Verknüpfung, aber keine löst sich in dieser Datei auf (${unresolved} unaufgelöst, ${this._num(unresolvedXg)} xG ohne Zuordnung) — die Schlüsselpässe selbst fehlen, wie in einem gekürzten Sample. Nichts wird auf Verdacht gutgeschrieben.`;
      } else {
        reasonEn = `xA not read: ${resolved} key passes resolved but none of their shots carries provider xG, so there is no xA total to read.`;
        reasonDe = `xA nicht gelesen: ${resolved} Schlüsselpässe ließen sich auflösen, aber keiner ihrer Schüsse trägt Anbieter-xG, also gibt es keine lesbare xA-Summe.`;
      }
    }

    if (!valid && invalidXg > 0) {
      reasonEn += ` ${invalidXg} shot(s) carried unusable provider xG (outside [0,1] or non-finite), counted as unknown, never clamped to 0 or 1.`;
      reasonDe += ` ${invalidXg} Schuss/Schüsse trugen unverwertbares Anbieter-xG (außerhalb [0,1] oder nicht endlich), als unbekannt gezählt, nie auf 0 oder 1 geklemmt.`;
    }

    return {
      valid, reasonEn, reasonDe,
      shots: shots.length, shotsWithXg, shotsNoXg: shots.length - shotsWithXg,
      shotsWithKeyPassId, resolved, credited, unresolved, noKeyPass,
      linkedNoXg, selfLinked, crossTeam, nonPassLink, duplicateIds, invalidXg,
      linkageCoverage,
      assistedShare: shots.length === 0 ? NaN : credited / shots.length,
      totalXg, creditedXa, unassistedXg, unresolvedXg, anomalyXg,
      gradeLabel: this._grade(credited, linkageCoverage),
      players: valid ? playerLines : [],
      teams: valid ? teamLines : [],
    };
  },

  headlineEn(r) {
    if (!r.valid) return r.reasonEn;
    const top = r.players[0];
    return `Chance creation (xA): ${top.player} (${top.team}) leads with ${this._num(top.xa)} xA from ${top.keyPasses} key passes and ${this._num(top.xag)} xAG (xG ${this._num(top.xg)} + xA ${this._num(top.xa)}). ${r.credited} of ${r.shots} shots carry a credited creator; ${r.noKeyPass} had no key pass recorded and ${r.unresolved} key-pass links did not resolve in this file (linkage coverage ${this._pct(r.linkageCoverage)}, reliability ${r.gradeLabel}).` + this._invalidNoteEn(r);
  },
  headlineDe(r) {
    if (!r.valid) return r.reasonDe;
    const top = r.players[0];
    return `Chancenkreation (xA): ${top.player} (${top.team}) führt mit ${this._num(top.xa)} xA aus ${top.keyPasses} Schlüsselpässen und ${this._num(top.xag)} xAG (xG ${this._num(top.xg)} + xA ${this._num(top.xa)}). ${r.credited} von ${r.shots} Schüssen haben einen gutgeschriebenen Vorbereiter; ${r.noKeyPass} hatten keinen erfassten Schlüsselpass und ${r.unresolved} Schlüsselpass-Verknüpfungen ließen sich in dieser Datei nicht auflösen (Verknüpfungsabdeckung ${this._pct(r.linkageCoverage)}, Zuverlässigkeit ${r.gradeLabel}).` + this._invalidNoteDe(r);
  },
  guidedEn(r) {
    if (!r.valid) return [r.reasonEn,
      "It does not prove nobody created chances — only that this file cannot attribute them. Shots without a recorded key pass are counted, never treated as zero creation.",
      "Next check: import the full event file (not a trimmed sample) from a source that records key-pass linkage, then read xA again."];
    return [
      `Means: xA here is the provider xG of shots a player's key passes created (${this._num(r.creditedXa)} credited across ${r.credited} shots, linkage coverage ${this._pct(r.linkageCoverage)}, reliability ${r.gradeLabel}); xAG adds the player's own xG. The approx. 95% ranges on each line are finishing variance around the provider's numbers, not model uncertainty.` + this._invalidNoteEn(r),
      "Does not prove: overall creative quality, cause, or value of passes that created no shot — those earn 0 in this definition, unlike pass-level xA models. It is not adjusted for minutes, opponent, game state or set pieces, and team xAG double-counts assisted shots, so read team xG and xA separately.",
      "Next check: the same lines per 90 with real minutes, split by set piece vs open play, against a same-role cohort (BenchmarkDistribution), and the key passes themselves on video before acting."];
  },
  guidedDe(r) {
    if (!r.valid) return [r.reasonDe,
      "Das beweist nicht, dass niemand Chancen kreiert hat — nur, dass diese Datei sie nicht zuordnen kann. Schüsse ohne erfassten Schlüsselpass werden gezählt, nie als null Kreation gewertet.",
      "Nächste Prüfung: die vollständige Ereignisdatei (kein gekürztes Sample) aus einer Quelle mit Schlüsselpass-Verknüpfung importieren, dann xA erneut lesen."];
    return [
      `Bedeutung: xA ist hier das Anbieter-xG der Schüsse, die die Schlüsselpässe eines Spielers kreiert haben (${this._num(r.creditedXa)} gutgeschrieben bei ${r.credited} Schüssen, Verknüpfungsabdeckung ${this._pct(r.linkageCoverage)}, Zuverlässigkeit ${r.gradeLabel}); xAG addiert das eigene xG. Die ca. 95%-Spannen je Zeile sind Abschlussvarianz um die Anbieterwerte, keine Modellunsicherheit.` + this._invalidNoteDe(r),
      "Beweist nicht: allgemeine Kreativqualität, Ursache oder den Wert von Pässen ohne anschließenden Schuss — die erhalten in dieser Definition 0, anders als bei passbezogenen xA-Modellen. Nicht bereinigt um Minuten, Gegner, Spielstand oder Standards; Team-xAG zählt assistierte Schüsse doppelt, also Team-xG und -xA getrennt lesen.",
      "Nächste Prüfung: dieselben Zeilen pro 90 mit echten Minuten, getrennt nach Standard und offenem Spiel, gegen eine Vergleichsgruppe gleicher Rolle (BenchmarkDistribution) und die Schlüsselpässe selbst im Video, bevor gehandelt wird."];
  },
  csvRow(p) {
    const csv = (s) => '"' + String(s == null ? "" : s).replace(/"/g, '""') + '"';
    return [csv(p.player), csv(p.team), String(p.shots), this._num(p.xg),
      String(p.keyPasses), this._num(p.xa), this._num(p.xag),
      this._num(p.xaLow), this._num(p.xaHigh), csv(p.gradeLabel),
      "xA = provider xG of shots assisted via key_pass_id; event data only"].join(",");
  },
};
