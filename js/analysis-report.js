/* Analysis report / export (Dec 2026, data-analysis professional upgrade, JS lane).
   Pure logic, no DOM, no network, no storage. Load AFTER
   js/analysis-calibration.js. Deterministic: the same input produces the
   same markdown and CSV byte for byte — timestamps are provenance fields
   the caller supplies, never read from the clock here.

   A report that cannot show its methods, n, intervals, caveats and
   provenance is a screenshot with extra steps. Every export from this
   module therefore carries:
     - provenance (source, match/sample identity, attribution, data kind),
     - one row per metric with n, estimate, interval, level, reliability
       grade and the exact method string from AnalysisCalibration,
     - guided interpretation per metric (what it means / what it does NOT
       prove / next check),
     - the standing caveats: event data only, no tracking, independence
       assumptions, sample-vs-match, grades are not correctness.

   If AnalysisCalibration is not loaded, build() throws instead of emitting
   an uncalibrated report dressed up as a calibrated one. */

const AnalysisReport = {
  VERSION: 1,

  _cal() {
    if (typeof AnalysisCalibration === "undefined" || !AnalysisCalibration) {
      throw new Error("AnalysisCalibration is not loaded — load js/analysis-calibration.js before js/analysis-report.js. Refusing to export an uncalibrated report.");
    }
    return AnalysisCalibration;
  },

  _str(v) {
    return v === null || v === undefined ? "" : String(v);
  },

  /* RFC 4180 CSV cell: quote when the value contains a comma, quote or
     newline; double internal quotes. */
  _csvCell(v) {
    const s = this._str(v);
    return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  },

  _mdCell(v) {
    return this._str(v).replace(/\|/g, "\\|").replace(/\r?\n/g, " ");
  },

  _fmt(v, digits) {
    return typeof v === "number" && Number.isFinite(v) ? v.toFixed(digits === undefined ? 4 : digits) : "";
  },

  /* Normalise one caller metric into a report row. Metric shapes:
       { id, label, kind: "rate", k, n, coverage?, missingness?, prior? }
       { id, label, kind: "xg", shots: [p | {xg, goal}] }
       { id, label, kind: "xg-total", total, shots }
       { id, label, kind: "mean", values: [numbers], unit? }
       { id, label, kind: "count", k, exposure, unit? }
       { id, label, kind: "calibration", predictions: [], outcomes: [], bins? }
     Unknown kinds are kept as an explicit invalid row, never dropped
     silently — a missing row in an export looks like a zero. */
  _row(metric) {
    const C = this._cal();
    const m = metric && typeof metric === "object" ? metric : {};
    const id = this._str(m.id) || "metric";
    const label = this._str(m.label) || id;
    let reading = null;
    let guideKind = "";
    let estimate = null;
    let estimateText = "";
    if (m.kind === "rate") {
      reading = C.wilson(m.k, m.n, { level: m.level, coverage: m.coverage, missingness: m.missingness });
      guideKind = "rate";
      estimate = reading.rate;
      estimateText = reading.valid ? `${reading.k}/${reading.n} = ${C.pct(reading.rate, 1)}` : "no events";
      if (m.prior && typeof m.prior === "object") {
        const shrunk = C.shrinkRate(m.k, m.n, m.prior);
        reading.shrinkage = shrunk;
        estimateText += `; shrunk ${C.pct(shrunk.shrunkRate, 1)} toward ${shrunk.priorLabel} (weight on data ${C.pct(shrunk.weightOnData)})`;
      }
    } else if (m.kind === "xg") {
      reading = C.xgSum(m.shots, { level: m.level });
      guideKind = "xg";
      estimate = reading.total;
      estimateText = reading.valid ? `${C.num(reading.total)} xG` : "no xG recorded";
    } else if (m.kind === "xg-total") {
      reading = C.xgTotalOnly(m.total, m.shots, { level: m.level });
      guideKind = "xg";
      estimate = reading.total;
      estimateText = reading.valid ? `${C.num(reading.total)} xG (stored total)` : "no xG total stored";
    } else if (m.kind === "mean") {
      reading = C.meanInterval(m.values, { level: m.level });
      guideKind = "mean";
      estimate = reading.mean;
      estimateText = reading.mean === null ? "no observations" : `${C.num(reading.mean)}${m.unit ? " " + m.unit : ""}`;
    } else if (m.kind === "count") {
      reading = C.poissonCount(m.k, m.exposure, { level: m.level });
      guideKind = "count";
      estimate = reading.rate;
      estimateText = `${reading.k} in ${reading.exposure}${m.unit ? " " + m.unit : ""} = ${C.num(reading.rate)} per unit`;
    } else if (m.kind === "calibration") {
      reading = C.calibrationCheck(m.predictions, m.outcomes, { bins: m.bins, eps: m.eps });
      guideKind = "calibration";
      estimate = reading.brier;
      estimateText = reading.valid
        ? `Brier ${C.num(reading.brier, 3)}, log loss ${C.num(reading.logLoss, 3)}, ECE ${C.num(reading.ece, 3)}`
        : "no valid pairs";
    } else {
      return {
        id, label, kind: this._str(m.kind) || "unknown", valid: false,
        n: "", estimate: null, estimateText: "unsupported metric kind — not computed",
        lo: null, hi: null, level: "", grade: "", method: "none (unsupported kind)",
        missing: "", coverage: "", reading: null,
        guide: {
          means: `${label}: this metric kind is not supported by the report builder, so no number is shown.`,
          doesNotProve: "A missing row does not prove the value is zero.",
          nextCheck: "Next check: export it as a rate, xG sum, mean, count or calibration check. " + C.DATA_LABEL,
        },
      };
    }
    const guide = C.guide(guideKind, { label, reading });
    return {
      id, label, kind: m.kind, valid: !!reading.valid,
      n: reading.n === undefined ? "" : reading.n,
      estimate, estimateText,
      lo: reading.lo === undefined ? null : reading.lo,
      hi: reading.hi === undefined ? null : reading.hi,
      level: reading.level === undefined ? "" : reading.level,
      grade: reading.reliability ? reading.reliability.grade : "",
      gradeReasons: reading.reliability ? reading.reliability.reasons.join("; ") : "",
      method: reading.method || "",
      assumption: reading.assumption || "",
      missing: reading.missing === undefined ? (reading.dropped === undefined ? "" : reading.dropped) : reading.missing,
      coverage: reading.reliability && reading.reliability.coverage !== null
        ? reading.reliability.coverage : "",
      reading, guide,
    };
  },

  /* Standing caveats printed in every export. Caller notes are added,
     never substituted for these. */
  caveats(extra) {
    const C = this._cal();
    const list = [
      C.DATA_LABEL + " Off-ball movement, spacing and speed cannot be read from event data and are not claimed here.",
      "Intervals cover sampling/outcome variability under the stated assumptions (independent events, provider xG at face value). They do not cover coding errors, an unrepresentative trimmed sample, or model error for this level of football.",
      "Reliability grades A-D summarise sample size, coverage and missingness only. They are not grades for correctness, importance or coaching value.",
      "A sample count is the sample's count, not the match total, unless provenance says the file is complete.",
      "Nothing here proves cause. Opponent, game state, score, venue and logging method move every one of these numbers.",
      "Shrunk estimates, where shown, depend on the stated prior. The raw estimate and n are always shown alongside.",
    ];
    for (const note of Array.isArray(extra) ? extra : []) {
      if (typeof note === "string" && note.trim()) list.push(note.trim());
    }
    return list;
  },

  /* Build { markdown, csv, rows, provenance, caveats } from
     { title, provenance: {...}, metrics: [...], notes: [...] }.
     Provenance fields (all optional, all printed, blanks stay blank so a
     reader can see what was not recorded): source, sourceUrl, matchLabel,
     sample (true/false), fullEventCount, eventsUsed, attribution,
     dataKind, generatedAt, generatedBy, loggingMethod. */
  build(input) {
    const C = this._cal();
    const src = input && typeof input === "object" ? input : {};
    const title = this._str(src.title) || "Match analysis report";
    const prov = src.provenance && typeof src.provenance === "object" ? src.provenance : {};
    const provenance = {
      source: this._str(prov.source),
      sourceUrl: this._str(prov.sourceUrl),
      matchLabel: this._str(prov.matchLabel),
      sample: prov.sample === true ? "yes — trimmed sample, counts are the sample's"
        : prov.sample === false ? "no — complete file as supplied" : "",
      fullEventCount: prov.fullEventCount === undefined ? "" : this._str(prov.fullEventCount),
      eventsUsed: prov.eventsUsed === undefined ? "" : this._str(prov.eventsUsed),
      attribution: this._str(prov.attribution),
      dataKind: this._str(prov.dataKind) || "event data only (no tracking)",
      loggingMethod: this._str(prov.loggingMethod),
      generatedAt: this._str(prov.generatedAt),
      generatedBy: this._str(prov.generatedBy) || `Trequo AnalysisReport v${this.VERSION} / AnalysisCalibration v${C.VERSION}`,
    };
    const rows = (Array.isArray(src.metrics) ? src.metrics : []).map((m) => this._row(m));
    const caveats = this.caveats(src.notes);

    const md = [];
    md.push(`# ${title}`, "");
    md.push("## Provenance", "");
    md.push("| Field | Value |", "| --- | --- |");
    const provRows = [
      ["Source", provenance.source], ["Source URL", provenance.sourceUrl],
      ["Match / sample", provenance.matchLabel], ["Trimmed sample?", provenance.sample],
      ["Full event count (if known)", provenance.fullEventCount],
      ["Events used", provenance.eventsUsed],
      ["Data kind", provenance.dataKind],
      ["Logging method", provenance.loggingMethod],
      ["Attribution", provenance.attribution],
      ["Generated at (caller-supplied)", provenance.generatedAt],
      ["Generated by", provenance.generatedBy],
    ];
    for (const [k, v] of provRows) md.push(`| ${this._mdCell(k)} | ${this._mdCell(v) || "(not recorded)"} |`);
    md.push("", "## Results", "");
    md.push("| Metric | n | Estimate | Interval | Level | Reliability | Method |");
    md.push("| --- | ---: | --- | --- | ---: | :---: | --- |");
    for (const r of rows) {
      const interval = r.lo === null || r.hi === null ? "n/a" : `${this._fmt(r.lo)} to ${this._fmt(r.hi)}`;
      md.push(`| ${this._mdCell(r.label)} | ${this._mdCell(r.n)} | ${this._mdCell(r.estimateText)} | ${interval} | ${r.level ? r.level + "%" : ""} | ${r.grade} | ${this._mdCell(r.method)} |`);
    }
    if (!rows.length) md.push("| (no metrics supplied) |  |  |  |  |  |  |");
    md.push("", "## How to read each metric", "");
    for (const r of rows) {
      md.push(`### ${r.label}`, "");
      md.push(`- What it means: ${r.guide.means}`);
      md.push(`- What it does NOT prove: ${r.guide.doesNotProve}`);
      md.push(`- ${r.guide.nextCheck}`);
      if (r.gradeReasons) md.push(`- Reliability ${r.grade}: ${r.gradeReasons}.`);
      if (r.assumption) md.push(`- Assumption: ${r.assumption}`);
      if (r.kind === "calibration" && r.reading && r.reading.valid) {
        md.push("", "| Predicted bin | n | Mean prediction | Observed rate | Gap |",
          "| --- | ---: | ---: | ---: | ---: |");
        for (const b of r.reading.bins) {
          md.push(`| ${b.lo.toFixed(2)}-${b.hi.toFixed(2)} | ${b.n} | ${b.meanPrediction === null ? "" : b.meanPrediction.toFixed(3)} | ${b.observedRate === null ? "" : b.observedRate.toFixed(3)} | ${b.gap === null ? "" : b.gap.toFixed(3)} |`);
        }
        md.push("");
      }
    }
    md.push("## Methods", "");
    md.push("- Rates: Wilson score interval (behaves at k=0 and k=n and at small n, unlike the textbook normal interval).");
    md.push("- xG sums: Poisson-binomial normal approximation (approx) from per-shot probabilities — a predictive range for goals from chances like these, not a confidence interval for chance quality. Stored totals only: Poisson normal approximation (approx), wider.");
    md.push("- Means: Student-t interval (df = n-1, normal z beyond df=30). Counts: Poisson normal approximation (approx), with a rule-of-three style upper bound at zero.");
    md.push("- Calibration: Brier score, log loss with stated clipping, ECE over equal-width bins, Brier skill against the constant base-rate forecast.");
    md.push("- Shrinkage, where shown: Beta/normal prior with the prior and its strength stated next to the number.");
    md.push("- Reliability A-D: n>=200 A-eligible, n>=50 B, n>=15 C, else D; coverage/missingness downgrade or cap as stated per row.");
    md.push("", "## Caveats", "");
    for (const c of caveats) md.push(`- ${c}`);
    md.push("");
    const markdown = md.join("\n");

    const header = ["metric_id", "label", "kind", "valid", "n", "estimate", "estimate_text",
      "interval_lo", "interval_hi", "level_pct", "reliability_grade", "grade_reasons",
      "method", "assumption", "missing_or_dropped", "coverage",
      "what_it_means", "what_it_does_not_prove", "next_check",
      "source", "match_label", "data_kind", "attribution", "generated_at", "generated_by"];
    const lines = [header.join(",")];
    for (const r of rows) {
      lines.push([
        r.id, r.label, r.kind, r.valid ? "yes" : "no", r.n,
        this._fmt(r.estimate, 6), r.estimateText,
        this._fmt(r.lo, 6), this._fmt(r.hi, 6), r.level, r.grade, r.gradeReasons,
        r.method, r.assumption, r.missing, r.coverage === "" ? "" : this._fmt(r.coverage, 4),
        r.guide.means, r.guide.doesNotProve, r.guide.nextCheck,
        provenance.source, provenance.matchLabel, provenance.dataKind,
        provenance.attribution, provenance.generatedAt, provenance.generatedBy,
      ].map((v) => this._csvCell(v)).join(","));
    }
    const csv = lines.join("\n") + "\n";
    return { title, markdown, csv, rows, provenance, caveats };
  },

  /* One team's report from StatsBomb-shaped events. `sb` is the StatsBomb
     object (passed in so this module has no hidden global dependency;
     falls back to a global StatsBomb if present). Metrics: pass
     completion, progressive-pass share, pressing forced-error rate, xG
     sum, defensive-line mean, and xG calibration (predicted xG vs goals)
     when shots carry both. Every metric is event-data only. */
  teamReport(sb, events, team, provenance) {
    this._cal();
    const SB = sb || (typeof StatsBomb !== "undefined" ? StatsBomb : null);
    if (!SB) throw new Error("teamReport needs the StatsBomb object (pass it in, or load js/statsbomb.js first).");
    const name = team || "This team";
    const passes = SB.passMap(events, team);
    const complete = passes.filter((p) => p.complete).length;
    const progressive = passes.filter((p) => p.progressive).length;
    const triggers = SB.pressingTriggers(events, team);
    const forced = triggers.filter((t) => t.outcome === "forced error").length;
    const shots = SB.shotMap(events, team);
    const line = SB.defensiveLineHeight(events, team);
    const lineValues = SB.located(SB.eventsFor(events, team))
      .filter((e) => SB.DEFENSIVE_ACTION_TYPES.includes(e.type))
      .map((e) => e.x);
    const metrics = [
      { id: "pass-completion", label: `${name} pass completion (located passes)`, kind: "rate", k: complete, n: passes.length },
      { id: "progressive-pass-share", label: `${name} progressive share of located passes (10+ yards toward goal)`, kind: "rate", k: progressive, n: passes.length },
      { id: "press-forced-error-rate", label: `${name} forced-error rate among presses that met the ball (derived trigger rule)`, kind: "rate", k: forced, n: triggers.length },
      { id: "xg-sum", label: `${name} xG sum`, kind: "xg", shots: shots.map((s) => ({ xg: s.xg, goal: s.goal })) },
      { id: "defensive-line-mean-x", label: `${name} defensive-action mean x (yards from own goal, attacking-right frame)`, kind: "mean", values: lineValues, unit: "yards" },
      {
        id: "xg-calibration", label: `${name} shot xG calibration (predicted xG vs goals, this sample only)`,
        kind: "calibration",
        predictions: shots.filter((s) => s.xg !== null && s.xg !== undefined).map((s) => s.xg),
        outcomes: shots.filter((s) => s.xg !== null && s.xg !== undefined).map((s) => (s.goal ? 1 : 0)),
      },
    ];
    const prov = { ...(provenance || {}) };
    if (!prov.source) prov.source = SB.SOURCE || "StatsBomb Open Data";
    if (!prov.sourceUrl) prov.sourceUrl = SB.SOURCE_URL || "";
    if (!prov.attribution) prov.attribution = SB.ATTRIBUTION || "";
    if (prov.eventsUsed === undefined) prov.eventsUsed = (events || []).length;
    const notes = [
      "Pressing triggers are derived (Pressure event followed by an opponent pass/carry/receipt within 3 seconds and 10 yards); the stored files carry no under-pressure flag.",
      `Defensive line read from ${line.count} defensive actions; under 5 the app itself says the line cannot be read.`,
      "Pass metrics cover located passes only; passes without a location are outside n.",
    ];
    return this.build({ title: `${name} — calibrated event-data report`, provenance: prov, metrics, notes });
  },

  /* Cross-match report from MatchHistory summaries
     ({ opponent, goalsUs, shotsUs, xgUs, ... }). Per-match means carry
     t intervals over matches (n = matches, usually small — the grade will
     say so), conversion is a Wilson rate over shots, and the stored xG
     total gets the wider Poisson approximation because per-shot
     probabilities were not stored. */
  historyReport(summaries, provenance) {
    this._cal();
    const list = (Array.isArray(summaries) ? summaries : []).filter((s) => s && typeof s === "object");
    const num = (v) => (typeof v === "number" && Number.isFinite(v) ? v : null);
    const perMatch = (key) => list.map((s) => num(s[key])).filter((v) => v !== null);
    const goals = perMatch("goalsUs").reduce((a, v) => a + v, 0);
    const shots = perMatch("shotsUs").reduce((a, v) => a + v, 0);
    const xgTotal = perMatch("xgUs").reduce((a, v) => a + v, 0);
    const metrics = [
      { id: "goals-per-match", label: "Goals (us) per match", kind: "mean", values: perMatch("goalsUs") },
      { id: "shots-per-match", label: "Shots (us) per match", kind: "mean", values: perMatch("shotsUs") },
      { id: "xg-per-match", label: "xG (us) per match (stored summaries)", kind: "mean", values: perMatch("xgUs") },
      { id: "conversion", label: "Shot conversion (goals / shots, us)", kind: "rate", k: goals, n: shots },
      { id: "xg-total-stored", label: "xG (us) total across stored matches", kind: "xg-total", total: xgTotal, shots },
    ];
    const prov = { ...(provenance || {}) };
    if (!prov.source) prov.source = "Trequo match history (coach-logged events)";
    if (prov.eventsUsed === undefined) {
      prov.eventsUsed = list.reduce((a, s) => a + (num(s.n) || 0), 0);
    }
    const notes = [
      `n for per-match means is matches (${list.length}), not events. A handful of matches cannot support a trend claim.`,
      "Stored summaries keep xG totals, not per-shot probabilities, so the xG-total interval is the wider Poisson approximation.",
      "Opponents differ between matches; nothing here adjusts for opponent strength.",
    ];
    return this.build({ title: "Match history — calibrated event-data report", provenance: prov, metrics, notes });
  },
};
