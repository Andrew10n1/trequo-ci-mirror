const WORKFLOW_KEY = "pitchcraft.workflow.v1";
const WORKFLOW_STAGE_ROUTES = [
  ["board", "board"],
  ["session", "session"],
  ["gameModel", "model"],
];

const Workflow = {
  records: [],
  activeId: null,
  load() {
    try {
      const saved = JSON.parse(localStorage.getItem(WORKFLOW_KEY)) || {};
      this.records = Array.isArray(saved.records)
        ? saved.records.filter((record) =>
          record && typeof record.id === "string" &&
          typeof record.problem === "string" &&
          (record.status === "active" || record.status === "completed") &&
          record.stages && typeof record.stages === "object" &&
          record.stages.match && typeof record.stages.match === "object")
          .map((record) => ({
            ...record,
            baselines: record.baselines && typeof record.baselines === "object"
              ? record.baselines
              : { board: null, session: null },
          }))
        : [];
      this.activeId = this.records.some((record) => record.id === saved.activeId && record.status === "active")
        ? saved.activeId
        : null;
    } catch {
      this.records = [];
      this.activeId = null;
    }
  },
  save() {
    this.records = this.records.slice(0, 20);
    localStorage.setItem(WORKFLOW_KEY, JSON.stringify({
      records: this.records,
      activeId: this.activeId,
    }));
  },
  active() {
    return this.records.find((record) => record.id === this.activeId && record.status === "active") || null;
  },
  completed() {
    return this.records.filter((record) => record.status === "completed");
  },
  start(problem, match) {
    const text = String(problem || "").trim();
    if (text.length < 20) throw new Error("Describe the coaching problem in at least 20 characters.");
    if (!match || !Array.isArray(match.events) || match.events.length === 0) {
      throw new Error("Log at least one match event before starting a coaching cycle.");
    }
    if (this.active()) throw new Error("Finish or resume the active coaching cycle first.");
    const record = {
      id: `cycle-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
      createdAt: Date.now(),
      updatedAt: Date.now(),
      status: "active",
      problem: text,
      stages: {
        match: {
          savedAt: Date.now(),
          artifact: {
            summary: String(match.summary || ""),
            patterns: Array.isArray(match.patterns) ? match.patterns.slice(0, 12) : [],
            events: match.events.slice(-40),
            notes: String(match.notes || "").slice(0, 4000),
          },
        },
      },
      baselines: {
        board: this.readStored("pitchcraft.board.v2"),
        session: this.readStored("pitchcraft.session.v1"),
      },
    };
    this.records.unshift(record);
    this.activeId = record.id;
    this.save();
    return record;
  },
  recordStage(stage, artifact) {
    const order = ["board", "session", "gameModel"];
    const index = order.indexOf(stage);
    if (index < 0) throw new Error("Unknown coaching cycle stage.");
    const record = this.active();
    if (!record) throw new Error("There is no active coaching cycle.");
    const prerequisite = index === 0 ? "match" : order[index - 1];
    if (!record.stages[prerequisite]) throw new Error(`Complete the ${prerequisite} step first.`);
    if (!artifact || typeof artifact !== "object") throw new Error("Save a coaching artifact before continuing.");
    for (const laterStage of order.slice(index + 1)) delete record.stages[laterStage];
    record.stages[stage] = { savedAt: Date.now(), artifact };
    record.updatedAt = Date.now();
    this.save();
    return record;
  },
  complete(reflection) {
    const text = String(reflection || "").trim();
    if (text.length < 20) throw new Error("Write a reflection of at least 20 characters.");
    const record = this.active();
    if (!record) throw new Error("There is no active coaching cycle.");
    if (!record.stages.board || !record.stages.session || !record.stages.gameModel) {
      throw new Error("Complete the Board, Session and Game Model steps before reflecting.");
    }
    record.reflection = text;
    record.completedAt = Date.now();
    record.updatedAt = record.completedAt;
    record.status = "completed";
    this.activeId = null;
    this.save();
    return record;
  },
  assessmentEvidence(record, scenario, response) {
    const stages = record.stages || {};
    const match = stages.match?.artifact || {};
    const board = stages.board?.artifact || {};
    const boardSnapshot = board.snapshot || {};
    const session = stages.session?.artifact || {};
    const model = stages.gameModel?.artifact || {};
    const events = Array.isArray(match.events) ? match.events.slice(-2) : [];
    const phases = Array.isArray(boardSnapshot.phases) ? boardSnapshot.phases.slice(0, 2) : [];
    const items = Array.isArray(session.items) ? session.items : Array.isArray(session.blocks) ? session.blocks : [];
    const point = (value) => Array.isArray(value)
      ? value.slice(0, 2).map((coordinate) => typeof coordinate === "number" && Number.isFinite(coordinate) ? coordinate : null)
      : [];
    const intOr = (value, fallback) => typeof value === "number" && Number.isInteger(value) ? value : fallback;
    return {
      problem: String(record.problem || "").slice(0, 220),
      match: {
        summary: String(match.summary || `${match.eventCount || events.length} logged events`).slice(0, 140),
        patterns: Array.isArray(match.patterns) ? match.patterns.slice(0, 1).map((item) => String(item).slice(0, 90)) : [],
        events: events.filter((e) => e && typeof e === "object").map((event) => ({
          type: String(event.type || "").slice(0, 30),
          team: String(event.team || "").slice(0, 10),
          period: intOr(event.period, 1),
          minute: intOr(event.minute, 0),
          zone: String(event.zone || "").slice(0, 30),
        })),
      },
      board: {
        phases: phases.filter((p) => p && typeof p === "object").map((phase) => ({
          name: String(phase.name || "").slice(0, 32),
          actions: (Array.isArray(phase.arrows) ? phase.arrows : []).filter((a) => a && typeof a === "object").slice(0, 1).map((arrow) => ({
            type: String(arrow.type || "").slice(0, 16),
            from: point(arrow.from),
            to: point(arrow.to),
          })),
        })),
        rationale: String(board.rationale || "").slice(0, 220),
      },
      session: {
        title: String(session.title || "").slice(0, 80),
        objective: String(session.objective || "").slice(0, 140),
        blocks: items.filter((i) => i && typeof i === "object").slice(0, 2).map((item) => ({
          name: String(item.text || item.name || "").slice(0, 80),
          focus: String(item.focus || "").slice(0, 80),
          minutes: item.mins || item.minutes || 0,
        })),
        rationale: String(session.rationale || "").slice(0, 220),
      },
      gameModel: {
        phase: String(model.phase || "").slice(0, 32),
        principle: String(model.principle || "").slice(0, 220),
      },
      reflection: String(record.reflection || "").slice(0, 320),
      transferSituation: String(scenario || "").trim().slice(0, 300),
      transferResponse: String(response || "").trim().slice(0, 450),
    };
  },
  parseAssessment(reply) {
    const raw = String(reply || "").replace(/^```(?:json)?/i, "").replace(/```$/, "").trim();
    const match = raw.match(/\{[\s\S]*\}/);
    if (!match) throw new Error("Coach K returned no cycle assessment rubric.");
    let result;
    try {
      result = JSON.parse(match[0]);
    } catch {
      throw new Error("Coach K returned invalid cycle assessment JSON.");
    }
    const rubric = {};
    for (const key of ["application", "reasoning", "evidence", "transfer"]) {
      const score = result[key];
      if (typeof score !== "number" || !Number.isFinite(score) || score < 0 || score > 10) {
        throw new Error("Coach K returned an invalid cycle assessment score.");
      }
      rubric[key] = score;
    }
    const feedback = typeof result.feedback === "string" ? result.feedback.trim() : "";
    if (!feedback) throw new Error("Coach K returned no cycle assessment feedback.");
    return { rubric, feedback };
  },
  recordAssessment(id, assessment) {
    const record = this.records.find((item) => item.id === id && item.status === "completed");
    if (!record) throw new Error("Completed coaching cycle not found.");
    if (!assessment || typeof assessment !== "object" || !assessment.rubric) {
      throw new Error("Cycle assessment is incomplete.");
    }
    const rubric = {};
    for (const key of ["application", "reasoning", "evidence", "transfer"]) {
      const score = assessment.rubric[key];
      if (typeof score !== "number" || !Number.isFinite(score) || score < 0 || score > 10) {
        throw new Error("Cycle assessment contains an invalid score.");
      }
      rubric[key] = score;
    }
    if (typeof assessment.feedback !== "string" || assessment.feedback.trim().length === 0) {
      throw new Error("Cycle assessment feedback is required.");
    }
    if (typeof assessment.scenario !== "string" || assessment.scenario.trim().length < 20
        || typeof assessment.response !== "string" || assessment.response.trim().length < 20) {
      throw new Error("A transfer situation and response are required.");
    }
    record.assessment = {
      rubric,
      feedback: assessment.feedback.trim(),
      scenario: assessment.scenario.trim(),
      response: assessment.response.trim(),
      assessedAt: Date.now(),
    };
    this.save();
    return record.assessment;
  },
  nextRoute() {
    const record = this.active();
    if (!record) return "match";
    return WORKFLOW_STAGE_ROUTES.find(([stage]) => !record.stages[stage])?.[1] || "growth";
  },
  readStored(key) {
    try {
      const value = localStorage.getItem(key);
      return value ? JSON.parse(value) : null;
    } catch {
      return null;
    }
  },
  escape(value) {
    return String(value ?? "").replace(/[&<>"']/g, (char) => ({
      "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
    })[char]);
  },
};
