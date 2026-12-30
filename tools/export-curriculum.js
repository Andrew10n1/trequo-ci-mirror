const fs = require("node:fs");
// Fail-closed hardening (alltracks lane 3, 2026-12-20): every skip/warn below is
// collected and aborts the export before anything is written. A partial or
// silently degraded curriculum must never reach the Android asset.
const exportWarnings = [];
const warn = (msg) => exportWarnings.push(String(msg));
const requireFile = (p, label) => { if (!fs.existsSync(p)) throw new Error("required export input missing: " + label + " (" + p + ")"); };
const path = require("node:path");
// Sidecar JSON keys are data, not code: "__proto__"/"constructor"/"toString"
// must never resolve through Object.prototype (lessons["__proto__"] is truthy
// and Object.assign onto it pollutes every object in the exporter).
const own = (obj, key) => !!obj && Object.prototype.hasOwnProperty.call(obj, key);
const safeFields = (fields) => Object.fromEntries(Object.entries(fields || {})
  .filter(([k]) => k !== "__proto__" && k !== "constructor" && k !== "prototype"));

const sourcePath = path.join(__dirname, "..", "js", "tracks.js");
const boardSourcePath = path.join(__dirname, "..", "js", "board.js");
const outputPath = path.resolve(process.argv[2] || path.join(__dirname, "..", "android", "app", "src", "main", "assets", "curriculum.json"));
const source = fs.readFileSync(sourcePath, "utf8");
const data = new Function(
  "window",
  "document",
  "localStorage",
  `${source}\n; return { tracks: TRACKS, lessons: LESSONS };`,
)({}, {}, { getItem: () => null, setItem: () => {} });
const boardSource = fs.readFileSync(boardSourcePath, "utf8");
const templates = new Function("window", "document", "localStorage", `${boardSource}\n; return TEMPLATES;`)({}, {}, {
  getItem: () => null,
  setItem: () => {},
});

// Phase 2 — Foundation track (js/foundation/f-*.js + js/tracks-foundation.js).
// Merged into the base curriculum BEFORE the whitelist mapping below, so the
// Foundation lessons go through the same field mapping as the existing lessons.
// (js/tracks.js itself is untouched — it is 3.7 MB and cannot be edited through
// the connector; the Foundation track lives in new files by design.)
const contentDir = path.join(__dirname, "..", "content");
const foundationDir = path.join(__dirname, "..", "js", "foundation");
const foundationFiles = fs.existsSync(foundationDir)
  ? fs.readdirSync(foundationDir).filter((f) => f.startsWith("f-") && f.endsWith(".js")).sort().map((f) => path.join(foundationDir, f))
  : [];
const foundationMain = path.join(__dirname, "..", "js", "tracks-foundation.js");
requireFile(foundationMain, "js/tracks-foundation.js"); if (!foundationFiles.length) throw new Error("no js/foundation/f-*.js files"); if (true) {
  const NL = String.fromCharCode(10);
  const foundationSource = foundationFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
    + NL + fs.readFileSync(foundationMain, "utf8");
  const foundation = new Function("window", "document", "localStorage",
    foundationSource + NL + "; return { track: FOUNDATION_TRACK, lessons: FOUNDATION_LESSONS };",
  )({}, {}, { getItem: () => null, setItem: () => {} });
  for (const [id, lesson] of Object.entries(foundation.lessons)) {
    if (own(data.lessons, id) || id === "__proto__") warn("foundation: skipped " + id + " (already in js/tracks.js)");
    else data.lessons[id] = lesson;
  }
  if (data.tracks.some((t) => t.id === foundation.track.id)) warn("foundation: track " + foundation.track.id + " already exists, skipped");
  else data.tracks.push(foundation.track);
}
// Phase 2 — B track (js/b/b-*.js + js/tracks-b.js), 4 Dec 2026. Same pattern as
// the Foundation merge above: merged BEFORE the whitelist mapping, so the B
// lessons go through the same field mapping as the existing lessons.
// (js/tracks.js itself is untouched — it is 3.7 MB and cannot be edited through
// the connector; the B track lives in new files by design. The track lists only
// the 10 new lessons b-01–b-10; the 85 mapped existing lessons move in with the
// later track-migration step, see docs/redesign/b-track-mapping.md.)
const bDir = path.join(__dirname, "..", "js", "b");
const bFiles = fs.existsSync(bDir)
  ? fs.readdirSync(bDir).filter((f) => f.startsWith("b-") && f.endsWith(".js")).sort().map((f) => path.join(bDir, f))
  : [];
const bMain = path.join(__dirname, "..", "js", "tracks-b.js");
requireFile(bMain, "js/tracks-b.js"); if (!bFiles.length) throw new Error("no js/b/b-*.js files"); if (true) {
  const NL = String.fromCharCode(10);
  const bSource = bFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
    + NL + fs.readFileSync(bMain, "utf8");
  const b = new Function("window", "document", "localStorage",
    bSource + NL + "; return { track: B_TRACK, lessons: B_LESSONS };",
  )({}, {}, { getItem: () => null, setItem: () => {} });
  for (const [id, lesson] of Object.entries(b.lessons)) {
    if (own(data.lessons, id) || id === "__proto__") warn("b: skipped " + id + " (already in js/tracks.js)");
    else data.lessons[id] = lesson;
  }
  if (data.tracks.some((t) => t.id === b.track.id)) warn("b: track " + b.track.id + " already exists, skipped");
  else data.tracks.push(b.track);
}
// Phase 2 — A track (js/a/a-*.js + js/tracks-a.js), 4 Dec 2026. Same pattern as
// the Foundation/B merges above: merged BEFORE the whitelist mapping, so the A
// lessons go through the same field mapping as the existing lessons.
// (js/tracks.js itself is untouched — it is 3.7 MB and cannot be edited through
// the connector; the A track lives in new files by design. The track lists only
// the 55 new lessons a-01–a-55; the 85 mapped existing lessons move in with the
// later track-migration step, see docs/redesign/a-track-mapping.md.)
const aDir = path.join(__dirname, "..", "js", "a");
const aFiles = fs.existsSync(aDir)
  ? fs.readdirSync(aDir).filter((f) => f.startsWith("a-") && f.endsWith(".js")).sort().map((f) => path.join(aDir, f))
  : [];
const aMain = path.join(__dirname, "..", "js", "tracks-a.js");
requireFile(aMain, "js/tracks-a.js"); if (!aFiles.length) throw new Error("no js/a/a-*.js files"); if (true) {
  const NL = String.fromCharCode(10);
  const aSource = aFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
    + NL + fs.readFileSync(aMain, "utf8");
  const a = new Function("window", "document", "localStorage",
    aSource + NL + "; return { track: A_TRACK, lessons: A_LESSONS };",
  )({}, {}, { getItem: () => null, setItem: () => {} });
  for (const [id, lesson] of Object.entries(a.lessons)) {
    if (own(data.lessons, id) || id === "__proto__") warn("a: skipped " + id + " (already in js/tracks.js)");
    else data.lessons[id] = lesson;
  }
  if (data.tracks.some((t) => t.id === a.track.id)) warn("a: track " + a.track.id + " already exists, skipped");
  else data.tracks.push(a.track);
}
// Phase 2 — P track (js/p/p-*.js + js/tracks-p.js), 4 Dec 2026. Same pattern as
// the Foundation/B/A merges above: merged BEFORE the whitelist mapping, so the P
// lessons go through the same field mapping as the existing lessons.
// (js/tracks.js itself is untouched — it is 3.7 MB and cannot be edited through
// the connector; the P track lives in new files by design. The track lists only
// the 120 new lessons p-01–p-120 (40 Pro-only + 80 deepening); the 28 mapped
// existing lessons move in with the later track-migration step, see
// docs/redesign/p-track-mapping.md; the blueprint's Pro total of 120 is complete
// (part 3, 4 Dec 2026: data p-93–p-101, psychology p-102–p-109, communication
// p-110–p-116, game-model/analysis depth p-117–p-120).)
const pDir = path.join(__dirname, "..", "js", "p");
const pFiles = fs.existsSync(pDir)
  ? fs.readdirSync(pDir).filter((f) => f.startsWith("p-") && f.endsWith(".js")).sort().map((f) => path.join(pDir, f))
  : [];
const pMain = path.join(__dirname, "..", "js", "tracks-p.js");
requireFile(pMain, "js/tracks-p.js"); if (!pFiles.length) throw new Error("no js/p/p-*.js files"); if (true) {
  const NL = String.fromCharCode(10);
  const pSource = pFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
    + NL + fs.readFileSync(pMain, "utf8");
  const p = new Function("window", "document", "localStorage",
    pSource + NL + "; return { track: P_TRACK, lessons: P_LESSONS };",
  )({}, {}, { getItem: () => null, setItem: () => {} });
  for (const [id, lesson] of Object.entries(p.lessons)) {
    if (own(data.lessons, id) || id === "__proto__") warn("p: skipped " + id + " (already in js/tracks.js)");
    else data.lessons[id] = lesson;
  }
  if (data.tracks.some((t) => t.id === p.track.id)) warn("p: track " + p.track.id + " already exists, skipped");
  else data.tracks.push(p.track);
}
// Stage 4 fix pass, 3 Dec 2026: `apply` must be an ARRAY of apply-it steps
// (spec §1.1/§2.1 correction #3, matching js/tracks.js). All 73 revision
// sidecars (content/lesson-revisions-b*.json) carry `apply` as a plain STRING,
// and the old whitelist (`lesson.apply || []`) passed a truthy string through
// verbatim, so a string landed in curriculum.json. Normalize at both merge
// points below (whitelist mapping + revision overrides); the revision lanes
// are separately converting their sidecars to arrays — this is the safety
// net, not a substitute.
const normalizeApply = (value) =>
  Array.isArray(value) ? value : (typeof value === "string" && value.trim() ? [value] : []);
const lessons = Object.fromEntries(Object.entries(data.lessons).map(([id, lesson]) => [
  id,
  {
    id,
    title: lesson.title,
    track: lesson.track,
    unverifiedSource: !!lesson.unverifiedSource,
    sourceReferences: lesson.sourceReferences || [],
    claimNotes: lesson.claimNotes || [],
    outcome: lesson.outcome,
    teachingPoints: lesson.teachingPoints,
    professional: lesson.professional,
    practicalTask: lesson.practicalTask,
    transferChallenge: lesson.transferChallenge,
    scenes: (lesson.scenes || []).map(({ cap, read, anim, week, diagram, visual }) => ({ cap, read, anim: anim && anim.entities && anim.entities.length ? anim : undefined, week, diagram, ...(visual ? { visual } : {}) })), // strip empty-entities anim filler
    situationScene: {
      cap: lesson.situationScene?.cap || "",
      read: lesson.situationScene?.read || "",
      anim: lesson.situationScene?.anim?.entities?.length ? lesson.situationScene.anim : null, // strip empty-entities anim filler
      diagram: lesson.situationScene?.diagram || null,
      week: lesson.situationScene?.week || null,
      // Realism label (#25, depth audit 2026-12-04, Requirements §5.2):
      // every situation scene is an authored hypothetical ("your team...")
      // unless the lesson file explicitly says otherwise. A verified
      // real-match anchor never makes the scene itself real — it is
      // attached at lesson level (realMatchAnchor, below) so the renderer
      // can show it separately.
      hypothetical: lesson.situationScene?.hypothetical === false ? false : true,
    },
    critique: lesson.critique || [],
    apply: normalizeApply(lesson.apply),
    quiz: (lesson.quiz || []).map(({ q, opts, correct, why }) => ({ q, opts, correct, why })),
    // Honesty label (gap #5): a preparation note on lessons that teach
    // leadership / stakeholder / relationship skills as PREPARATION —
    // doing them needs a real team. Only the 43 labelled P lessons carry
    // it; the field is omitted otherwise so old lessons are unchanged.
    ...(lesson.preparation ? { preparation: lesson.preparation } : {}),
    ...(lesson.sequence ? { sequence: lesson.sequence } : {}),
  },
]));

// Sidecar real-match anchors (content/real-match-anchors.json, #25):
// a VERIFIED anchor (named match, date, sequence, source) is attached at
// lesson level as realMatchAnchor. Partial entries (real material with no
// single named match) are NOT attached and do NOT flip the scene to real —
// the scene stays hypothetical, and the partial material is only recorded
// in the sidecar. An anchor for a lesson id that does not exist warns.
const anchorsPath = path.join(__dirname, "..", "content", "real-match-anchors.json");
requireFile(anchorsPath, "content/real-match-anchors.json"); if (true) {
  const anchors = JSON.parse(fs.readFileSync(anchorsPath, "utf8"));
  for (const [lessonId, anchor] of Object.entries(anchors.verified || {})) {
    if (!own(lessons, lessonId)) { warn(`real-match-anchors: skipped ${lessonId} (no such lesson)`); continue; }
    const { match, date, venue, score, sequence, source } = anchor;
    lessons[lessonId].realMatchAnchor = { match, date, ...(venue ? { venue } : {}), ...(score ? { score } : {}), sequence, source };
  }
}

fs.mkdirSync(path.dirname(outputPath), { recursive: true });
// Sidecar concept visuals (content/scene-visuals.json): attach a visual only when the scene caption still starts with
// the recorded anchorCap, so an edited or reordered scene never receives a visual meant for another one.
const sidecarPath = path.join(__dirname, "..", "content", "scene-visuals.json");
requireFile(sidecarPath, "content/scene-visuals.json"); if (true) {
  const sidecar = JSON.parse(fs.readFileSync(sidecarPath, "utf8"));
  for (const [lessonId, byIndex] of Object.entries(sidecar.visuals || {})) {
    for (const [index, entry] of Object.entries(byIndex)) {
      const scene = own(lessons, lessonId) && Array.isArray(lessons[lessonId].scenes) ? lessons[lessonId].scenes[Number(index)] : undefined;
      const { anchorCap, ...visual } = entry;
      if (scene && anchorCap && String(scene.cap || "").startsWith(anchorCap)) scene.visual = visual;
      else warn(`scene-visuals: skipped ${lessonId}[${index}] (anchor no longer matches)`);
    }
  }
}
// Sidecar pitch animations (content/scene-pitch.json, hand-authored): players and ball moving through the situation the
// scene's own text describes. Attached only when the scene draws nothing yet and its caption still starts with anchorCap.
// Runs before the diagram sidecar, so a scene with a pitch animation never also receives a generated diagram.
const pitchSidecarPath = path.join(__dirname, "..", "content", "scene-pitch.json");
requireFile(pitchSidecarPath, "content/scene-pitch.json"); if (true) {
  const pitch = JSON.parse(fs.readFileSync(pitchSidecarPath, "utf8"));
  for (const [lessonId, byIndex] of Object.entries(pitch.visuals || {})) {
    const lesson = own(lessons, lessonId) ? lessons[lessonId] : undefined;
    for (const [index, entry] of Object.entries(byIndex)) {
      const scene = lesson && lesson.scenes[Number(index)];
      const drawn = scene && ((scene.anim && Array.isArray(scene.anim.entities) && scene.anim.entities.length) || scene.week);
      // schematic:true entries (honesty-blocked lessons, 2026-12-27) are
      // labelled role-figure schematics on the pitch canvas: they replace
      // any diagram/week/visual/anim the scene carried, because
      // AnimatedSceneView draws a diagram instead of the pitch when both
      // exist -- the schematic must be the rendered surface, not hidden
      // behind cards. Zones are steps/rooms/stations, figures are roles;
      // no identities, stats or tracking are claimed.
      // replace:true entries (remaining-12 + weakest batch, 2026-12-27)
      // are pitch-true re-authorings of a scene that already drew a
      // weaker anim/diagram: same replacement semantics, no schematic
      // claim -- the authored pitch scene is the rendered surface.
      if (scene && (entry.schematic || entry.replace) && entry.anchorCap && String(scene.cap || "").startsWith(entry.anchorCap)) {
        scene.anim = entry.anim;
        delete scene.diagram;
        delete scene.week;
        delete scene.visual;
        if (entry.spot) scene.spot = entry.spot;
      }
      else if (scene && !drawn && entry.anchorCap && String(scene.cap || "").startsWith(entry.anchorCap)) {
        scene.anim = entry.anim;
        // Optional "find it on the pitch" exercise for this scene: question, shown frame, target points, radius, answer.
        if (entry.spot) scene.spot = entry.spot;
      }
      else warn(`scene-pitch: skipped ${lessonId}[${index}] (anchor no longer matches or scene already drawn)`);
    }
  }
}
// Sidecar scene diagrams (content/scene-diagrams.json, generated by tools/generate-scene-diagrams.js from each lesson's own
// text): a box-and-arrow diagram for scenes that otherwise draw nothing. Attached only to a scene that still has no drawn
// content and whose caption still starts with the recorded anchorCap, so an edited or reordered scene never receives a
// diagram meant for another one. Key "situation" targets the lesson's situation scene.
const diagramSidecarPath = path.join(__dirname, "..", "content", "scene-diagrams.json");
requireFile(diagramSidecarPath, "content/scene-diagrams.json");
if (true) { // TREQUO_SKIP_SCENE_DIAGRAMS removed: skipping diagrams silently undraws 359 scenes
  const hasDrawn = (s) => !!s && ((s.anim && Array.isArray(s.anim.entities) && s.anim.entities.length > 0) || (s.diagram && Array.isArray(s.diagram.nodes) && s.diagram.nodes.length > 0) || (s.week && s.week.days));
  const diagrams = JSON.parse(fs.readFileSync(diagramSidecarPath, "utf8"));
  for (const [lessonId, byKey] of Object.entries(diagrams.visuals || {})) {
    const lesson = own(lessons, lessonId) ? lessons[lessonId] : undefined;
    if (!lesson) { warn(`scene-diagrams: skipped ${lessonId} (no such lesson)`); continue; }
    for (const [key, entry] of Object.entries(byKey)) {
      const scene = key === "situation" ? lesson.situationScene : lesson.scenes[Number(key)];
      if (scene && !hasDrawn(scene) && entry.anchorCap && String(scene.cap || "").startsWith(entry.anchorCap)) scene.diagram = entry.diagram;
    }
  }
}
// Sidecar team colours (content/scene-team-colors.json): append a visible colour key to the scene caption.
const teamColorPath = path.join(__dirname, "..", "content", "scene-team-colors.json");
requireFile(teamColorPath, "content/scene-team-colors.json"); if (true) {
  const tc = JSON.parse(fs.readFileSync(teamColorPath, "utf8"));
  for (const [lessonId, byIndex] of Object.entries(tc.limeIs || {})) {
    for (const [index, team] of Object.entries(byIndex)) {
      const scene = own(lessons, lessonId) && Array.isArray(lessons[lessonId].scenes) ? lessons[lessonId].scenes[Number(index)] : undefined;
      if (!scene) { warn(`scene-team-colors: skipped ${lessonId}[${index}]`); continue; }
      const other = team === "blue" ? "red" : "blue";
      const KN = { lime: "lime", pink: "pink", yellow: "yellow", violet: "violet" };
      const key = team && typeof team === "object" && team.lime === "your team" && team.pink === "opponent"
        ? "Farben auf dem Bildschirm: Limette = eigenes Team, Pink = Gegner."
        : team && typeof team === "object"
        ? "Colours on screen: " + Object.entries(team).map(([c, t]) => `${KN[c] || c} = ${t}`).join(", ") + "."
        : team === "generic"
        ? "Colours on screen are generic here: lime and pink are not assigned to the book's red, blue or yellow teams."
        : team === "neutral-only"
          ? "Colours on screen: yellow = neutral player."
          : `Colours on screen: lime = the book's ${team} team, pink = the book's ${other} team.`;
      scene.cap = `${scene.cap}${/[.?!]$/.test(scene.cap) ? " " : ". "}${key}`;
    }
  }
}
// Sidecar why-it-matters (content/lesson-why.json): lesson.whyItMatters = {text, basis, source?, locator?, claimId?}.
// Attached only to lessons that exist; basis is "book", "registry" or "authored" (same meaning as scene visuals).
const whyPath = path.join(__dirname, "..", "content", "lesson-why.json");
requireFile(whyPath, "content/lesson-why.json"); if (true) {
  const why = JSON.parse(fs.readFileSync(whyPath, "utf8"));
  for (const [lessonId, entry] of Object.entries(why.lessons || {})) {
    if (own(lessons, lessonId) && entry && typeof entry.text === "string" && entry.text.trim()) lessons[lessonId].whyItMatters = entry;
    else warn(`lesson-why: skipped ${lessonId}`);
  }
}
// Phase 2 — why sidecars (content/lesson-why-f-*.json, content/lesson-why-r-*.json, content/lesson-why-b-*.json, content/lesson-why-a-*.json, content/lesson-why-p-*.json, plus the bare content/lesson-why-b.json — see 4 Dec 2026 note in docs/redesign/06-phase2-format-spec.md §4).
// Same attach rule as the base file: only lessons that exist, only non-empty text.
// Shape is {"lessons": {id: {text, basis, source?, locator?, claimId?}}} — the
// export sets lesson.whyItMatters to the whole entry object.
for (const file of fs.readdirSync(contentDir).filter((f) => f.startsWith("lesson-why-f-") || f.startsWith("lesson-why-r-") || f.startsWith("lesson-why-b-") || f === "lesson-why-b.json" || f.startsWith("lesson-why-a-") || f.startsWith("lesson-why-p-")).sort()) {
  const whySide = JSON.parse(fs.readFileSync(path.join(contentDir, file), "utf8"));
  for (const [lessonId, entry] of Object.entries(whySide.lessons || {})) {
    if (own(lessons, lessonId) && entry && typeof entry.text === "string" && entry.text.trim()) lessons[lessonId].whyItMatters = entry;
    else warn("lesson-why: skipped " + lessonId + " (" + file + ")");
  }
}
// Sidecar lesson improvements (content/lesson-improvements.json, owner B): only these fields are copied, never titles or sources.
const improvementsPath = path.join(__dirname, "..", "content", "lesson-improvements.json");
const IMPROVEMENT_FIELDS = ["practicalTask", "transferChallenge", "apply", "critique", "quiz"];
requireFile(improvementsPath, "content/lesson-improvements.json"); if (true) {
  const improvements = JSON.parse(fs.readFileSync(improvementsPath, "utf8"));
  for (const [lessonId, entry] of Object.entries(improvements.lessons || {})) {
    if (!own(lessons, lessonId) || !entry || !entry.fields) { warn(`lesson-improvements: skipped ${lessonId}`); continue; }
    for (const field of IMPROVEMENT_FIELDS) {
      if (entry.fields[field] === undefined) continue;
      // Stage 4 fix pass, 4 Dec 2026: third `apply` route — a string `apply`
      // here used to be copied verbatim into the merged lesson (the whitelist
      // normalization above runs before this merge, so it could not catch it).
      // Normalize here, mirroring the revision-override merge below; all 65
      // `apply` fields are arrays today, so this is defence in depth.
      lessons[lessonId][field] = field === "apply" ? normalizeApply(entry.fields[field]) : entry.fields[field];
    }
  }
}
// Phase 2 — 73-lesson revision overrides (content/lesson-revisions-b*.json).
// Field-level overrides, applied AFTER lesson-improvements so a revision wins on
// any field it sets. Each key replaces the field wholesale; fields the sidecar
// does not mention keep the base text. `scenes` is never overridden. The
// original text stays untouched in js/tracks.js — the sidecar is reversible by
// deleting the file.
for (const file of fs.readdirSync(contentDir).filter((f) => f.startsWith("lesson-revisions-b") && f.endsWith(".json")).sort()) {
  const overrides = JSON.parse(fs.readFileSync(path.join(contentDir, file), "utf8"));
  for (const [lessonId, fields] of Object.entries(overrides)) {
    if (!own(lessons, lessonId)) { warn("lesson-revisions: skipped " + lessonId + " (" + file + ") — no such lesson"); continue; }
    // Stage 4 fix pass, 3 Dec 2026: a string `apply` in a revision sidecar
    // (73/73 revision lessons) becomes [string] here; the wholesale
    // Object.assign below used to copy the string verbatim into the merged
    // lesson. The whitelist normalization above is the second line of defence.
    const normalizedFields = safeFields(fields);
    if (normalizedFields.apply !== undefined) normalizedFields.apply = normalizeApply(normalizedFields.apply);
    Object.assign(lessons[lessonId], normalizedFields);
  }
}
// Sidecar authored lesson-visual data (content/lesson-visual-data.json,
// 2026-12-21): timeline blocks and anchored figures whose values encode
// numbers/categories the lesson itself states (basis cited per entry).
// Attached as lesson.visualTimeline / lesson.visualFigures for
// LessonSceneAdapter. Fail closed on any malformed entry: a value outside
// 0..1, an authored entry without values, a learner-set entry with values,
// or a flagged entry without a reason aborts the export via warn().
const visualDataPath = path.join(__dirname, "..", "content", "lesson-visual-data.json");
requireFile(visualDataPath, "content/lesson-visual-data.json"); if (true) {
  const visualData = JSON.parse(fs.readFileSync(visualDataPath, "utf8"));
  const validItems = (lessonId, kind, entry) => {
    const items = entry && entry.items;
    if (!Array.isArray(items)) { warn(`lesson-visual-data: ${lessonId} ${kind} items missing`); return false; }
    for (const item of items) {
      if (!item || typeof item.label !== "string" || !item.label.trim()) {
        warn(`lesson-visual-data: ${lessonId} ${kind} item without label`); return false;
      }
      if (item.value !== null && (typeof item.value !== "number" || item.value < 0 || item.value > 1)) {
        warn(`lesson-visual-data: ${lessonId} ${kind} value outside 0..1`); return false;
      }
    }
    return true;
  };
  // Other-locale draft labels (visual-figures-draft lane, 2026-12-21),
  // shared by timelines and figures: labelEn is a drafted English
  // rendering of a German primary label, labelDe a drafted German
  // rendering of an English primary label. Each must travel with its
  // CHECKED_PERSONAL_USE status (checked by Muse 2026-12-21, native review NOT done; legacy DRAFT_NEEDS_NATIVE_REVIEW also accepted), never both directions on one
  // item, and no other item keys are accepted. Drafts are never
  // shipped: stripped on merge so the asset (and LessonSceneAdapter's
  // label/value shape) is unchanged until a native reviewer signs off
  // and a later lane wires reviewed labels in. A draft label without
  // its status, or a status without its label, fails closed.
  const draftPair = (item, key) =>
    (item[key] === undefined) === (item[key + "Status"] === undefined)
    && (item[key] === undefined
      || (typeof item[key] === "string" && item[key].trim()
        && (item[key + "Status"] === "CHECKED_PERSONAL_USE" || item[key + "Status"] === "DRAFT_NEEDS_NATIVE_REVIEW")));
  const draftsValid = (entry) => entry.items.every((item) =>
    Object.keys(item).every((k) => k === "label" || k === "value"
      || k === "labelDe" || k === "labelDeStatus"
      || k === "labelEn" || k === "labelEnStatus")
    && draftPair(item, "labelDe") && draftPair(item, "labelEn")
    && !(item.labelDe !== undefined && item.labelEn !== undefined));
  const stripDrafts = (entry) => {
    const { dimensionDe, dimensionDeStatus, dimensionEn, dimensionEnStatus,
      basisDe, basisDeStatus, basisEn, basisEnStatus,
      flagReasonDe, flagReasonDeStatus, flagReasonEn, flagReasonEnStatus,
      ...shippedEntry } = entry;
    return {
      ...shippedEntry,
      items: entry.items.map((item) => {
        const { labelDe, labelDeStatus, labelEn, labelEnStatus,
          ...shipped } = item;
        return shipped;
      }),
    };
  };
  // Entry-level other-locale drafts (visual-dimbasis-draft lane,
  // 2026-12-21): dimension/basis/flagReason strings were the last
  // mixed-language visual label classes. Each present primary field
  // carries exactly one drafted rendering in the other language
  // (dimensionEn/dimensionDe, basisEn/basisDe, flagReasonEn/
  // flagReasonDe), each leaf flagged CHECKED_PERSONAL_USE,
  // never both directions, no draft for an absent field. Drafts are
  // stripped on merge (stripDrafts / subject merge below) so the
  // shipped asset is byte-identical until native review sign-off.
  const entryDraftsValid = (entry, fields) => fields.every((field) => {
    const en = field + "En", de = field + "De";
    if (entry[field] === undefined)
      return entry[en] === undefined && entry[en + "Status"] === undefined
        && entry[de] === undefined && entry[de + "Status"] === undefined;
    return draftPair(entry, en) && draftPair(entry, de)
      && (entry[en] !== undefined) !== (entry[de] !== undefined);
  });
  for (const [lessonId, entry] of Object.entries(visualData.timelines || {})) {
    if (!own(lessons, lessonId)) { warn(`lesson-visual-data: timeline for unknown lesson ${lessonId}`); continue; }
    if (!validItems(lessonId, "timeline", entry)) continue;
    // Timeline draft labels (visual-timelines-draft lane, 2026-12-21):
    // same checked-label pair rule and strip as figures, so timeline
    // drafts never ship in the asset or render until reviewed.
    if (!draftsValid(entry)
        || !entryDraftsValid(entry, ["dimension", "basis", "flagReason"])) {
      warn(`lesson-visual-data: ${lessonId} timeline item malformed`); continue;
    }
    const values = entry.items.map((i) => i.value);
    if (entry.mode === "authored" && (values.length < 2 || values.some((v) => v === null)))
      warn(`lesson-visual-data: ${lessonId} authored timeline needs >=2 stated values`);
    else if (entry.mode === "learner-set" && (values.length < 2 || values.some((v) => v !== null)))
      warn(`lesson-visual-data: ${lessonId} learner-set timeline must carry labels only`);
    else if (entry.mode === "mixed" && (values.length < 2 || !values.some((v) => v !== null)))
      warn(`lesson-visual-data: ${lessonId} mixed timeline needs a stated value`);
    else if (entry.mode === "flagged" && (values.length || !String(entry.flagReason || "").trim()))
      warn(`lesson-visual-data: ${lessonId} flagged timeline needs a reason and no items`);
    else if (!["authored", "learner-set", "mixed", "flagged"].includes(entry.mode))
      warn(`lesson-visual-data: ${lessonId} unknown timeline mode ${entry.mode}`);
    else lessons[lessonId].visualTimeline = stripDrafts(entry);
  }
  for (const [lessonId, entry] of Object.entries(visualData.figures || {})) {
    if (!own(lessons, lessonId)) { warn(`lesson-visual-data: figures for unknown lesson ${lessonId}`); continue; }
    if (!validItems(lessonId, "figures", entry)) continue;
    // Other-locale draft figure labels (visual-figures-draft lane,
    // 2026-12-21): shared flagged-draft pair rule and strip above.
    if (!draftsValid(entry)
        || !entryDraftsValid(entry, ["dimension", "basis"]))
      warn(`lesson-visual-data: ${lessonId} figure item malformed`);
    else if (!entry.items.length || entry.items.some((i) => i.value === null))
      warn(`lesson-visual-data: ${lessonId} figures need stated values`);
    else if (!String(entry.basis || "").trim() || !String(entry.dimension || "").trim())
      warn(`lesson-visual-data: ${lessonId} figures need a cited basis and dimension`);
    else lessons[lessonId].visualFigures = stripDrafts(entry);
  }
  // Authored subject scenes (visual-subject lane, 2026-12-21; M1/M1b
  // mechanism, visual-m1 lane): ordered subject items authored from the
  // lesson's own text (basis cited per entry), replacing the templated
  // diagram-node / teaching-point / apply[] derivation in
  // LessonSceneAdapter. Owners: STEP_DIAGRAM / DECISION_TREE /
  // COMPARISON_MASK / COMPACT_SCENE (subject/compact classes), plus
  // retiered lessons with no tracked players, no authored figures, or a
  // flagged timeline (retiered-subject-authored) and tracked-players
  // lessons without figures (tracked-subject-authored, items alongside
  // the tracked pitch). A subject scene on a lesson that already binds
  // a full tactical/anchored/freeze/timeline visual is an ownership
  // violation and aborts below -- it must never mask or inflate that
  // class. Items carry a label and, for decision trees only, a parent
  // index (must point at an earlier item, so cycles are impossible).
  // Fail closed on any other item shape; mechanic ownership and
  // per-mechanic shape (comparison = exactly two sides, tree = at
  // least one parent link, parents only on trees) are enforced in the
  // coverage derivation below.
  for (const [lessonId, entry] of Object.entries(visualData.subjectScenes || {})) {
    if (!own(lessons, lessonId)) { warn(`lesson-visual-data: subject scene for unknown lesson ${lessonId}`); continue; }
    const items = entry && entry.items;
    if (!Array.isArray(items) || items.length < 2) {
      warn(`lesson-visual-data: ${lessonId} subject scene needs >=2 items`); continue;
    }
    let valid = true;
    items.forEach((item, index) => {
      if (!item || typeof item.label !== "string" || !item.label.trim()) valid = false;
      else if (Object.keys(item).some((k) => k !== "label" && k !== "parent"
          && k !== "labelDe" && k !== "labelDeStatus"
          && k !== "labelEn" && k !== "labelEnStatus")) valid = false;
      // Other-locale draft labels (visual-otherlocale lane, 2026-12-21):
      // labelDe is a machine/agent-drafted German rendering of an English
      // primary label and must carry CHECKED_PERSONAL_USE on every
      // leaf. Drafts are never shipped: they are stripped below so the
      // asset (and LessonSceneAdapter's strict label/parent shape) is
      // unchanged until a native reviewer signs off and a later lane
      // wires reviewed labels in. A labelDe without its status, or a
      // status without a labelDe, fails closed.
      else if ((item.labelDe === undefined) !== (item.labelDeStatus === undefined))
        valid = false;
      else if (item.labelDe !== undefined
          && (typeof item.labelDe !== "string" || !item.labelDe.trim()
            || (item.labelDeStatus !== "CHECKED_PERSONAL_USE" && item.labelDeStatus !== "DRAFT_NEEDS_NATIVE_REVIEW")))
        valid = false;
      // Mirror (visual-otherlocale-en lane, 2026-12-21): labelEn is a
      // drafted English rendering of a German primary label, same
      // flagged-draft pair rule, stripped below so drafts never ship
      // or render until native review signs off.
      else if ((item.labelEn === undefined) !== (item.labelEnStatus === undefined))
        valid = false;
      else if (item.labelEn !== undefined
          && (typeof item.labelEn !== "string" || !item.labelEn.trim()
            || (item.labelEnStatus !== "CHECKED_PERSONAL_USE" && item.labelEnStatus !== "DRAFT_NEEDS_NATIVE_REVIEW")))
        valid = false;
      else if (item.parent !== undefined
          && (!Number.isInteger(item.parent) || item.parent < 0 || item.parent >= index))
        valid = false;
    });
    if (!entryDraftsValid(entry, ["dimension", "basis"])) valid = false;
    if (!valid) warn(`lesson-visual-data: ${lessonId} subject scene item malformed`);
    else if (!String(entry.basis || "").trim() || !String(entry.dimension || "").trim())
      warn(`lesson-visual-data: ${lessonId} subject scene needs a cited basis and dimension`);
    else lessons[lessonId].visualSubjectScene = stripDrafts(entry);
  }
  for (const [lessonId, entry] of Object.entries(visualData.timelines || {})) {
    if (own(lessons, lessonId) && entry.mode !== "flagged"
        && (!String(entry.basis || "").trim() || !String(entry.dimension || "").trim()))
      warn(`lesson-visual-data: ${lessonId} timeline needs a cited basis and dimension`);
  }
}
// Individually authored scenes (visuals570 lane, 2026-12-22): one
// lesson-specific composition (nodes/edges/zones/focal/five-beat script)
// for every one of the 570 lessons, enhancing the 240 full
// tactical/anchored lessons and replacing mechanic-templated composition
// for the other 330. Fail closed: missing, extra or malformed entries
// abort the export; coverage classes below stay honest and unchanged.
{
  const scenesPath = path.join(__dirname, "..", "content", "lesson-visual-scenes.json");
  requireFile(scenesPath, "content/lesson-visual-scenes.json");
  const authored = JSON.parse(fs.readFileSync(scenesPath, "utf8")).scenes || {};
  const compositions = new Set(["pitch", "half-pitch", "channel", "timeline",
    "tree", "comparison", "orbit", "grid", "ladder", "map", "lab", "board"]);
  for (const lessonId of Object.keys(lessons)) {
    const scene = authored[lessonId];
    if (!scene) { warn(`lesson-visual-scenes: missing scene for ${lessonId}`); continue; }
    const ids = new Set((scene.nodes || []).map((n) => n && n.id));
    const unit = (v) => typeof v === "number" && v >= 0 && v <= 1;
    const valid = compositions.has(scene.composition)
      && String(scene.basis || "").trim()
      && scene.focal && unit(scene.focal.x) && unit(scene.focal.y)
      && Array.isArray(scene.nodes) && scene.nodes.length >= 5
      && scene.nodes.every((n) => n && n.id && String(n.labelEn || "").trim()
        && String(n.labelDe || "").trim() && unit(n.x) && unit(n.y)
        && unit(n.x2) && unit(n.y2))
      && Array.isArray(scene.edges) && scene.edges.length >= 4
      && scene.edges.every((e) => e && ids.has(e.from) && ids.has(e.to))
      && Array.isArray(scene.zones) && scene.zones.length >= 1
      && scene.beats && ["situation", "attention", "commit", "reveal", "transfer"]
        .every((k) => scene.beats[k] && ids.has(scene.beats[k].focus));
    if (!valid) warn(`lesson-visual-scenes: malformed scene for ${lessonId}`);
    else lessons[lessonId].visualAuthoredScene = scene;
  }
  for (const lessonId of Object.keys(authored))
    if (!own(lessons, lessonId))
      warn(`lesson-visual-scenes: scene for unknown lesson ${lessonId}`);
}
// Honest visual coverage, ID by ID (visual-retier lane, 2026-12-21). The
// ledger tier/mechanic in content/lesson-visuals/batch*.json is a spec, not
// proof: 126 T1 lessons author no tracked players and 125 anchored lessons
// still have no authored figures (visual-reserve10 lane), so counting
// T1/anchored as full
// video-standard visuals would be false. lesson.visualCoverage is derived
// here from the batch mechanic plus the actual lesson body (tracked player
// entities, authored figures, timeline mode), mirroring
// LessonSceneAdapter's derivation exactly; the adapter cross-checks the
// shipped class at bind time and flags COVERAGE_MISMATCH on disagreement.
// Fail closed: batch files must cover exactly the exported lessons, a
// timeline mechanic without a sidecar entry aborts, and figures/timeline
// data on a lesson whose mechanic does not own it aborts.
{
  const batchFiles = [
    "batch1-lessons.json", "batch2-lessons.json", "batch3-lessons.json",
    "batch4-201-370-lessons.json", "batch4-371-570-lessons.json",
  ];
  const spec = new Map();
  for (const file of batchFiles) {
    const batchPath = path.join(__dirname, "..", "content", "lesson-visuals", file);
    requireFile(batchPath, "content/lesson-visuals/" + file);
    for (const entry of JSON.parse(fs.readFileSync(batchPath, "utf8")).lessons || []) {
      if (spec.has(entry.id)) warn(`visual-coverage: duplicate batch id ${entry.id}`);
      spec.set(entry.id, entry);
    }
  }
  const validPath = (entity) => Array.isArray(entity.path) && entity.path.length >= 1
    && entity.path.every((point) => Array.isArray(point) && point.length >= 2);
  const hasPlayers = (anim) => !!anim && (anim.entities || [])
    .some((entity) => entity && entity.type === "player" && validPath(entity));
  for (const [lessonId, lesson] of Object.entries(lessons)) {
    const entry = spec.get(lessonId);
    if (!entry) { warn(`visual-coverage: no batch spec for ${lessonId}`); continue; }
    const mechanic = entry.mechanic;
    const trackedPlayers = mechanic === "DECISION_FREEZE_FRAME"
      ? hasPlayers(lesson.situationScene && lesson.situationScene.anim)
      : (lesson.scenes || []).some((scene) => hasPlayers(scene && scene.anim));
    const figures = !!lesson.visualFigures;
    const subjectScene = !!lesson.visualSubjectScene;
    const timelineMode = lesson.visualTimeline ? lesson.visualTimeline.mode : null;
    if (figures && mechanic !== "ANCHORED_FIGURES_DATA")
      warn(`visual-coverage: ${lessonId} figures on ${mechanic} lesson`);
    if (timelineMode && mechanic !== "EDITABLE_TIMELINE")
      warn(`visual-coverage: ${lessonId} timeline on ${mechanic} lesson`);
    // M1/M1b ownership: beyond the subject/compact mechanics, a subject
    // scene may own only a lesson whose base class (without it) is
    // retiered-step-no-players, retiered-step-timeline-flagged, or
    // tracked-players-no-figures. On any full/timeline-authored lesson
    // it aborts the export instead of silently riding along.
    const subjectEligible = ["STEP_DIAGRAM", "DECISION_TREE",
        "COMPARISON_MASK", "COMPACT_SCENE"].includes(mechanic)
      || (mechanic === "TACTICAL_PITCH" && !trackedPlayers)
      || (mechanic === "DECISION_FREEZE_FRAME" && !trackedPlayers)
      || (mechanic === "ANCHORED_FIGURES_DATA" && !figures)
      || (mechanic === "EDITABLE_TIMELINE" && timelineMode === "flagged");
    if (subjectScene && !subjectEligible)
      warn(`visual-coverage: ${lessonId} subject scene on ${mechanic} lesson`
        + ` (tracked=${trackedPlayers} figures=${figures}`
        + ` timelineMode=${timelineMode})`);
    if (subjectScene && mechanic === "COMPARISON_MASK"
        && lesson.visualSubjectScene.items.length !== 2)
      warn(`visual-coverage: ${lessonId} comparison subject scene needs exactly 2 sides`);
    if (subjectScene && mechanic === "DECISION_TREE"
        && !lesson.visualSubjectScene.items.some((i) => i.parent !== undefined))
      warn(`visual-coverage: ${lessonId} tree subject scene needs a parent link`);
    if (subjectScene && mechanic !== "DECISION_TREE"
        && lesson.visualSubjectScene.items.some((i) => i.parent !== undefined))
      warn(`visual-coverage: ${lessonId} subject scene parent on non-tree ${mechanic}`);
    let coverageClass;
    if (mechanic === "TACTICAL_PITCH")
      coverageClass = trackedPlayers ? "tactical-tracked"
        : subjectScene ? "retiered-subject-authored" : "retiered-step-no-players";
    else if (mechanic === "ANCHORED_FIGURES_DATA")
      coverageClass = figures ? "anchored-figures"
        : trackedPlayers
          ? (subjectScene ? "tracked-subject-authored"
              : "tracked-players-no-figures")
          : subjectScene ? "retiered-subject-authored"
              : "retiered-step-no-players";
    else if (mechanic === "DECISION_FREEZE_FRAME")
      coverageClass = trackedPlayers ? "freeze-tracked"
        : subjectScene ? "retiered-subject-authored" : "retiered-step-no-players";
    else if (mechanic === "EDITABLE_TIMELINE") {
      if (!timelineMode) warn(`visual-coverage: ${lessonId} timeline mechanic without sidecar entry`);
      coverageClass = {
        authored: "timeline-authored", "learner-set": "timeline-learner-set",
        mixed: "timeline-mixed",
        // Flagged timeline with an authored subject scene: individualised
        // step items, still no timeline values (timelineMode stays
        // "flagged" in visualCoverage), never a timeline visual.
        flagged: subjectScene ? "retiered-subject-authored"
          : "retiered-step-timeline-flagged",
      }[timelineMode];
      if (!coverageClass) warn(`visual-coverage: ${lessonId} unknown timeline mode ${timelineMode}`);
    } else if (["STEP_DIAGRAM", "DECISION_TREE", "COMPARISON_MASK"].includes(mechanic))
      // Authored subject scene bound: individualised items, counted
      // separately from templated subject-items and never as a full
      // tactical/anchored visual.
      coverageClass = subjectScene ? "subject-scene-authored" : "subject-items";
    else if (mechanic === "COMPACT_SCENE")
      coverageClass = subjectScene ? "compact-scene-authored" : "compact-scene";
    else if (mechanic === "SOURCE_MEDIA") coverageClass = "source-media-placeholder";
    else warn(`visual-coverage: ${lessonId} unknown mechanic ${mechanic}`);
    if (coverageClass) lesson.visualCoverage = {
      class: coverageClass, tier: entry.tier, mechanic,
      authoredScene: !!lesson.visualAuthoredScene,
      trackedPlayers, figures, subjectScene,
      timelineMode: mechanic === "EDITABLE_TIMELINE" ? timelineMode : null,
    };
  }
  for (const lessonId of spec.keys())
    if (!own(lessons, lessonId)) warn(`visual-coverage: batch spec ${lessonId} has no lesson body`);
}
// Sidecar cross-track collections (content/collections.json, #23): read
// once, attached top-level at the write below. A collection is a view —
// its members keep their home tracks; nothing is renumbered.
const collectionsPath = path.join(__dirname, "..", "content", "collections.json");
requireFile(collectionsPath, "content/collections.json");
const collections = JSON.parse(fs.readFileSync(collectionsPath, "utf8")).collections;
// EN/DE extraction plan (2026-12-20): the shipped curriculum is the full
// 570-lesson / 12-track library authored in js/tracks.js + js/foundation,
// js/b, js/a, js/p. The previous whitelist exported only the 232-lesson
// licence set in content/lessons.json (tracks t9-t12) plus hidden legacy
// bodies cited by other features (375 lessons / 4 tracks), which left 195
// authored lessons out of the asset and made EN/DE slot extraction
// ledger-only for them. content/lessons.json is now used only for what it
// still owns: the licence-path prerequisites. Prerequisites are attached
// ONLY to licence-set track entries: LessonGate treats a present
// `prerequisites` array (even empty) as "unlocked when all listed are
// proficient", while a missing key keeps the sequential in-track rule, so
// attaching [] to the other 338 lessons would silently unlock them all.
// Collections are exported unfiltered; every member now resolves.
const setPath = path.join(__dirname, "..", "content", "lessons.json");
const outLessons = lessons;
const outCollections = collections;
let outTracks = data.tracks;
requireFile(setPath, "content/lessons.json"); if (true) {
  const setLessons = JSON.parse(fs.readFileSync(setPath, "utf8")).lessons;
  const prereqs = new Map(setLessons.map((l) => [l.id, l.prerequisites || []]));
  for (const [id, list] of prereqs) {
    if (!own(lessons, id)) throw new Error("lessons.json id without a lesson body: " + id);
    for (const p of list) if (!own(lessons, p)) throw new Error(`${id} has prerequisite ${p} outside the exported library`);
  }
  outTracks = data.tracks.map((t) => ({
    ...t,
    lessons: (t.lessons || []).map((l) => (prereqs.has(l.id) ? { ...l, prerequisites: prereqs.get(l.id) } : l)),
  }));
}
// B/A licence migration (W5, 2026-12-24): mapping docs are validated here;
// the 85+85 legacy lessons move into t10/t11 in the Android runtime
// overlay at load, so the shipped curriculum.json stays unmigrated.
// Docs absent (export tree): no
// move, logged, counts below stay at the unmigrated pins. Docs present but
// invalid (count/duplicate/unknown): fail closed via validateMapping.
// Ids come only from the docs; ledger/sidecars carry no legacy->B/A
// assignment (exhausted 2026-12-24, see tools/licence-migration.js).
let migrationDelta = {};
{
  const { parseMappingDoc, validateMapping } = require("./licence-migration");
  const docPaths = { t10: path.join(__dirname, "..", "docs", "redesign", "b-track-mapping.md"),
                     t11: path.join(__dirname, "..", "docs", "redesign", "a-track-mapping.md") };
  const present = Object.values(docPaths).filter((p) => fs.existsSync(p));
  if (present.length === 2) {
    const moves = { t10: parseMappingDoc(fs.readFileSync(docPaths.t10, "utf8"), "b-track-mapping.md"),
                    t11: parseMappingDoc(fs.readFileSync(docPaths.t11, "utf8"), "a-track-mapping.md") };
    validateMapping(moves, new Set(Object.keys(outLessons)));
    // Validate only: the shipped asset stays unmigrated and the Android
    // runtime overlay (LicenceMigrationOverlay) applies the B/A move at
    // load. Migrating at export double-counts licence-path lessons
    // (402 vs the 232 listing claim) and strips home-track chapters.
    console.log("licence migration validated; runtime overlay applies at load");
  } else if (present.length === 1) {
    throw new Error("licence migration: only one mapping doc present (" + present[0] + "); both or neither");
  } else {
    console.log("licence migration: mapping docs absent, export unmigrated (runtime overlay no-op)");
  }
}

// Fail closed on a partial library: a track entry without a body, or a body
// listed in no track, means the authoring merge above dropped lessons.
{
  const listed = new Set();
  for (const t of outTracks) for (const l of t.lessons || []) {
    if (!outLessons[l.id]) throw new Error(`track ${t.id} lists ${l.id} without a lesson body`);
    if (listed.has(l.id)) throw new Error(`${l.id} is listed in more than one track`);
    listed.add(l.id);
  }
  const unlisted = Object.keys(outLessons).filter((id) => !listed.has(id));
  if (unlisted.length) throw new Error("lesson bodies listed in no track: " + unlisted.join(", "));
}

// Fail closed on counts, chapters, scenes and quiz shape (570-lesson set).
{
  const EXPECTED = { t1: 4, t2: 29, t3: 40, t4: 181, t5: 7, t6: 50, t7: 24, t8: 3, t9: 47, t10: 10, t11: 55, t12: 120 };
  // W5: migrated export shifts the pins by exactly the applied delta
  // (t10 10->95, t11 55->140, source tracks down); unmigrated delta is {}.
  for (const [trackId, delta] of Object.entries(migrationDelta)) EXPECTED[trackId] += delta;
  const FLAT = new Set(["t1", "t5", "t8", "t9", "t10", "t11"]);
  if (outTracks.length !== 12) throw new Error(`expected 12 tracks, got ${outTracks.length}`);
  for (const t of outTracks) {
    if (EXPECTED[t.id] === undefined) throw new Error(`unexpected track ${t.id}`);
    if ((t.lessons || []).length !== EXPECTED[t.id])
      throw new Error(`track ${t.id} has ${(t.lessons || []).length} lessons, expected ${EXPECTED[t.id]}`);
    const ids = (t.lessons || []).map((l) => l.id);
    const chapters = t.chapters || [];
    if (FLAT.has(t.id)) { if (chapters.length) throw new Error(`flat track ${t.id} must not carry chapters`); }
    else {
      const covered = chapters.flatMap((c) => c.lessonIds || []);
      if (covered.length !== ids.length || new Set(covered).size !== ids.length || covered.some((id) => !ids.includes(id)))
        throw new Error(`track ${t.id} chapters do not cover every lesson exactly once`);
      const pos = new Map(ids.map((id, i) => [id, i]));
      for (const c of chapters) {
        if (!c.name || !c.lessonIds.length) throw new Error(`track ${t.id} has an empty/unnamed chapter`);
        for (let i = 1; i < c.lessonIds.length; i++)
          if (pos.get(c.lessonIds[i]) <= pos.get(c.lessonIds[i - 1])) throw new Error(`track ${t.id} chapter "${c.name}" out of global order`);
      }
    }
  }
  if (Object.keys(outLessons).length !== 570) throw new Error(`expected 570 lessons, got ${Object.keys(outLessons).length}`);
  const drawn = (sc) => !!sc && ((sc.anim && sc.anim.entities && sc.anim.entities.length) || (sc.diagram && sc.diagram.nodes && sc.diagram.nodes.length) || (sc.week && sc.week.days) || sc.visual);
  for (const lesson of Object.values(outLessons)) {
    if (!lesson.scenes || lesson.scenes.length < 3) throw new Error(`${lesson.id}: expected >=3 scenes`);
    for (const [i, sc] of lesson.scenes.entries()) {
      if (!String(sc.cap || "").trim()) throw new Error(`${lesson.id} scene ${i}: empty caption`);
      if (!drawn(sc)) throw new Error(`${lesson.id} scene ${i}: nothing drawn (anim/diagram/week/visual all empty)`);
    }
    if (!drawn(lesson.situationScene)) throw new Error(`${lesson.id}: situation scene draws nothing`);
    // Entity path shape (l3-3 parity lane, 2026-12-21): SC.M takes an array
    // of [x, y] points; a bare [x, y] point (l3-3 situationScene authored
    // SC.M(9, [30, 30], "us")) exported verbatim as path [30, 30], which no
    // renderer can walk, while the shipped asset carried the corrected
    // [[30, 30], [30, 30]] -- exporter/asset parity silently broken. Fail
    // closed on any entity whose path is not an array of numeric points so
    // a malformed scene can never ship or diverge from the asset again.
    for (const sc of [...lesson.scenes, lesson.situationScene])
      for (const entity of (sc && sc.anim && sc.anim.entities) || []) {
        if (!entity || entity.path === undefined) continue;
        const valid = Array.isArray(entity.path) && entity.path.length >= 1
          && entity.path.every((point) => Array.isArray(point) && point.length >= 2
            && point.every((n) => typeof n === "number" && Number.isFinite(n)));
        if (!valid) throw new Error(`${lesson.id}: entity ${entity.id || entity.type} has malformed path ${JSON.stringify(entity.path)}`);
      }
    if (!lesson.quiz || lesson.quiz.length < 4) throw new Error(`${lesson.id}: expected >=4 quiz items`);
    for (const [i, q] of lesson.quiz.entries())
      if (!q.q || !Array.isArray(q.opts) || q.opts.length < 2 || !Number.isInteger(q.correct) || q.correct < 0 || q.correct >= q.opts.length || !q.why)
        throw new Error(`${lesson.id} quiz ${i}: malformed (q/opts/correct/why)`);
    if (!lesson.whyItMatters) throw new Error(`${lesson.id}: whyItMatters missing after sidecar merge`);
  }
  const prereqKeys = outTracks.flatMap((t) => t.lessons).filter((l) => "prerequisites" in l).length;
  if (prereqKeys !== 232) throw new Error(`expected prerequisites on exactly the 232 licence lessons, got ${prereqKeys}`);
  // Collections shape is {id, title, lessons: [ids]} (content/collections.json;
  // CollectionsModel.java reads "lessons"). This check used to iterate
  // c.lessonIds, which never exists, so an unknown/duplicate member shipped
  // silently and the Android parser dropped it without a trace. Fail closed
  // on the real shape instead (curriculum-freshness lane, 2026-12-25).
  if (!Array.isArray(outCollections) || !outCollections.length)
    throw new Error("collections: content/collections.json must carry a non-empty collections array");
  const collectionIds = new Set();
  for (const c of outCollections) {
    if (!c.id || collectionIds.has(c.id)) throw new Error(`collection ${c.id}: duplicate/missing id`);
    collectionIds.add(c.id);
    if (!String(c.title || "").trim()) throw new Error(`collection ${c.id}: missing title`);
    if (!Array.isArray(c.lessons) || !c.lessons.length)
      throw new Error(`collection ${c.id}: lessons must be a non-empty array of lesson ids`);
    const members = new Set();
    for (const id of c.lessons) {
      if (members.has(id)) throw new Error(`collection ${c.id} lists lesson ${id} twice`);
      members.add(id);
      if (!own(outLessons, id)) throw new Error(`collection ${c.id} lists unknown lesson ${id}`);
    }
  }
  if (exportWarnings.length)
    throw new Error("export warnings (fail closed, nothing written):\n" + exportWarnings.join("\n"));
}

// Wire-all W6 exporter whitelist (2026-12-24): every premium/fixall content
// file is registered in content/export-whitelist.json with a disposition.
// Fail closed via warn(): a registered file that is missing, unparseable,
// missing a required top-level key, or whose declared standalone Android
// asset is missing/unparseable aborts the export before anything is
// written -- premium content can no longer land unwired and silent.
// content-registered rows have no Android asset yet; they are validated
// here and listed in the exported manifest so the app/wire lanes have one
// denominator to surface from. scripts/check_wireall_gates.py additionally
// fails on any asset file on disk that no whitelist row registers.
const whitelistPath = path.join(__dirname, "..", "content", "export-whitelist.json");
requireFile(whitelistPath, "content/export-whitelist.json");
const exportWhitelist = JSON.parse(fs.readFileSync(whitelistPath, "utf8"));
const whitelistManifest = [];
{
  const seenIds = new Set();
  for (const entry of exportWhitelist.entries || []) {
    if (!entry.id || seenIds.has(entry.id)) { warn(`export-whitelist: duplicate/missing id ${entry.id}`); continue; }
    seenIds.add(entry.id);
    for (const rel of [entry.content, ...(entry.asset ? [entry.asset] : [])]) {
      const abs = path.join(__dirname, "..", rel);
      if (!fs.existsSync(abs)) { warn(`export-whitelist ${entry.id}: missing ${rel}`); continue; }
      if (rel.endsWith(".json")) {
        let parsed;
        try { parsed = JSON.parse(fs.readFileSync(abs, "utf8")); }
        catch (e) { warn(`export-whitelist ${entry.id}: unparseable ${rel}`); continue; }
        if (rel === entry.content)
          for (const key of entry.requiredKeys || [])
            if (!parsed || typeof parsed !== "object" || !(key in parsed))
              warn(`export-whitelist ${entry.id}: ${rel} missing key ${key}`);
      }
    }
    whitelistManifest.push({ id: entry.id, content: entry.content,
      asset: entry.asset || null, disposition: entry.disposition });
  }
  if (!whitelistManifest.length) warn("export-whitelist: no entries registered");
}
// The whitelist block above runs AFTER the fail-closed check in the counts
// block, so its warn()s were collected and then written past: a missing or
// unparseable registered file shipped silently despite the "fail closed"
// comment (curriculum-freshness lane, 2026-12-25). Enforce every warning
// collected anywhere in the export before the single write below.
if (exportWarnings.length)
  throw new Error("export warnings (fail closed, nothing written):\n" + exportWarnings.join("\n"));
fs.writeFileSync(outputPath, JSON.stringify({
  tracks: outTracks,
  lessons: outLessons,
  boardTemplates: templates,
  // Cross-track collections (#23, depth audit 2026-12-04): views, not
  // renumberings — members keep their home tracks. Attached top-level
  // when content/collections.json exists; omitted otherwise.
  ...(outCollections ? { collections: outCollections } : {}),
  // Wire-all W6: premium/fixall whitelist manifest (additive top-level
  // key; CurriculumRepository reads tracks/lessons/boardTemplates by
  // name and ignores unknown keys).
  exportWhitelist: whitelistManifest,
}, null, 2) + "\n");
console.log(`Exported ${outTracks.length} tracks, ${Object.keys(outLessons).length} lessons and ${Object.keys(templates).length} board templates to ${outputPath}`);
