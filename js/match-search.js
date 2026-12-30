/* Match search-and-import (5 Dec 2026): the JS mirror of the Android pure-Java core
 * (PitchNormalizer, StatsBombCatalogue, FixtureSearch, YouTubeVideoSearch, ElevenFooty).
 * Same rules, same numbers, same refusal behaviour — the two must agree. No network, no
 * DOM, no device: parsers and normalisers only. The Android side is the source of truth
 * for the store; this file is the web/tooling mirror (import tooling, checks).
 *
 * One pitch model: 120 x 80, home attacks toward x = 120, y down from the attacker's
 * left touchline. Event data is per-team attacking frame (away team flipped); tracking
 * data is absolute and is never flipped.
 *
 * Licences (verified live 5 Dec 2026): StatsBomb Open Data is governed by the StatsBomb
 * Public Data User Agreement (non-commercial, attribution) — NOT CC BY-NC-SA 4.0.
 * 11footy is CC BY-NC 4.0, credit "11footy". Trequo is personal use only.
 */
"use strict";

/** StatsBomb managers is an array of {name}; older files may omit it. */
function managerName(team) {
  const ms = team && Array.isArray(team.managers) ? team.managers : [];
  return ms.map((m) => (m && m.name) || "").filter(Boolean).join(", ");
}

const MatchSearch = {
  // ---- the one pitch model (PitchNormalizer) ---------------------------------
  PITCH_LENGTH: 120,
  PITCH_WIDTH: 80,
  FOOTY_LENGTH_M: 105,
  FOOTY_WIDTH_M: 68,

  clamp(v, max) {
    if (v === null || v === undefined || !Number.isFinite(v)) return null;
    return Math.min(max, Math.max(0, v));
  },

  fromStatsBomb(x, y) {
    return [this.clamp(x, this.PITCH_LENGTH), this.clamp(y, this.PITCH_WIDTH)];
  },

  from11Footy(xM, yM) {
    if (!Number.isFinite(xM) || !Number.isFinite(yM)) return [null, null];
    return [
      this.clamp((xM * this.PITCH_LENGTH) / this.FOOTY_LENGTH_M, this.PITCH_LENGTH),
      this.clamp((yM * this.PITCH_WIDTH) / this.FOOTY_WIDTH_M, this.PITCH_WIDTH),
    ];
  },

  scale100(x, y) {
    if (!Number.isFinite(x) || !Number.isFinite(y)) return [null, null];
    return [
      this.clamp((x * this.PITCH_LENGTH) / 100, this.PITCH_LENGTH),
      this.clamp((y * this.PITCH_WIDTH) / 100, this.PITCH_WIDTH),
    ];
  },

  flip(x, y) {
    if (!Number.isFinite(x) || !Number.isFinite(y)) return [null, null];
    return [this.PITCH_LENGTH - this.clamp(x, this.PITCH_LENGTH),
      this.PITCH_WIDTH - this.clamp(y, this.PITCH_WIDTH)];
  },

  toFixed(x, y, awayTeam) {
    if (!Number.isFinite(x) || !Number.isFinite(y)) return [null, null];
    return awayTeam ? this.flip(x, y)
      : [this.clamp(x, this.PITCH_LENGTH), this.clamp(y, this.PITCH_WIDTH)];
  },

  // ---- shared text search ------------------------------------------------------
  tokens(query) {
    if (!query) return [];
    return String(query).trim().toLowerCase().split(/\s+/).filter(Boolean);
  },

  matchesAll(haystack, tokens) {
    const hay = String(haystack || "").toLowerCase();
    return (tokens || []).every((t) => hay.includes(t));
  },

  // ---- StatsBomb catalogue (StatsBombCatalogue) --------------------------------
  STATSBOMB_BASE: "https://raw.githubusercontent.com/hudl/open-data/master/data",
  STATSBOMB_SOURCE: "StatsBomb Open Data",
  STATSBOMB_LICENCE:
    "StatsBomb Open Data — StatsBomb Public Data User Agreement (non-commercial, attribution with logo; no redistribution, no commercial use of the data or derived analysis). Data: github.com/hudl/open-data.",
  // AMBER: custom agreement, not an open licence. Test/internal use only in a
  // shipped build unless StatsBomb gives written permission (dataset lane).
  STATSBOMB_SHIPPABLE: false,
  STATSBOMB_HONESTY:
    "StatsBomb is test/internal only (custom agreement, no distribution or commercial derived use). " +
    "Shippable catalogues are Wyscout, IDSSE and SkillCorner; any other match needs your own import or a video-only entry.",

  // Legally shippable catalogues (dataset lane findings). Counts are the
  // catalogue sizes, NOT a claim that every match is bundled or analysable
  // in-app today; `wired` says what the app can actually search/import now.
  SHIPPABLE_CATALOGUES: [
    { id: "wyscout", name: "Wyscout Open Data", licence: "CC BY 4.0",
      attribution: "Data: Wyscout Open Data, Pappalardo et al. 2019, CC BY 4.0, doi:10.6084/m9.figshare.c.4415000",
      matches: 1941, kind: "events (no xG)",
      coverage: "2017/18 big-5 leagues, World Cup 2018, Euro 2016",
      wired: "index parser + one bundled sample; full catalogue not yet bundled/searchable in-app" },
    { id: "idsse", name: "IDSSE tracking", licence: "CC BY 4.0",
      attribution: "Data: IDSSE (spoho-datascience), DFL-authorised, CC BY 4.0",
      matches: 7, kind: "tracking",
      coverage: "Bundesliga / 2. Bundesliga 2022/23",
      wired: "10-second sample windows bundled; full matches not bundled" },
    { id: "skillcorner", name: "SkillCorner Open Data", licence: "MIT",
      attribution: "Data: SkillCorner Open Data, MIT licence",
      matches: 10, kind: "tracking",
      coverage: "A-League Men sample matches",
      wired: "registry/tracking hook only; no in-app catalogue search yet" },
  ],
  // Never offer these as shippable data.
  EXCLUDED_SOURCES: [
    { id: "statsbomb", reason: "AMBER custom agreement: no distribution, no commercial derived use; test/internal only unless permission" },
    { id: "metrica", reason: "No licence found; excluded from shipped builds" },
  ],

  provenanceFor(sourceId) {
    const cat = this.SHIPPABLE_CATALOGUES.find((c) => c.id === sourceId);
    if (cat) return { source: cat.name, licence: cat.licence, attribution: cat.attribution, shippable: true };
    if (sourceId === "statsbomb") return { source: this.STATSBOMB_SOURCE, licence: this.STATSBOMB_LICENCE, attribution: "Data: StatsBomb Open Data (credit with logo)", shippable: false };
    if (sourceId === "11footy") return { source: "11footy", licence: this.FOOTY_LICENCE, attribution: 'Data: 11footy, CC BY-NC 4.0', shippable: false };
    return { source: String(sourceId || "unknown"), licence: "Licence not recorded — do not ship or redistribute", attribution: "", shippable: false };
  },

  /** Honest coverage line: never "any match". */
  coverageLine() {
    const total = this.SHIPPABLE_CATALOGUES.reduce((n, c) => n + c.matches, 0);
    return "Search covers " + total + " legally shippable catalogue matches ("
      + this.SHIPPABLE_CATALOGUES.map((c) => c.name + " " + c.matches).join(", ")
      + ") plus matches you import yourself. It does not cover every match ever played: "
      + "a match outside these catalogues has no event data here unless you import it.";
  },

  /** Guided next step from what a result actually has. Pure, no invention. */
  guidedNextStep(state) {
    const s = state || {};
    if (s.hasEvents) return { step: "analyse", label: "Open guided analysis",
      detail: "1) Read the score/xG story. 2) Check chance quality, not just shot count. 3) Pick one freeze moment and call the danger before the reveal. 4) Save one coaching point." };
    if (s.hasTracking) return { step: "tracking", label: "Open tracking view",
      detail: "Watch team shape and spacing first; tracking shows positions, not event outcomes, so pair it with the score and your own notes." };
    if (s.hasVideoOnly) return { step: "video-only", label: "Watch and tag it yourself",
      detail: "No event data for this match. Watch the official video, tag 3 moments (chance, press, set piece), then write what you would coach." };
    if (s.hasScoresOnly) return { step: "scores-only", label: "Scores only — import or watch",
      detail: "Only the result is known here. Import your own clip/data for analysis, or save it as video-only; do not read tactics into a scoreline." };
    return { step: "unavailable", label: "Not available with data",
      detail: "This match is outside the shippable catalogues. Options: import your own clip, save a verified official video as video-only, or pick a catalogue match. No data will be invented for it." };
  },

  // ---- fetch retry / cache honesty (pure policy; callers do the I/O) ----
  isRetryableStatus(status) { return status === 0 || status === 408 || status === 429 || status >= 500; },
  retryDelayMs(attempt) { const a = Number.isFinite(attempt) ? Math.max(0, Math.floor(attempt)) : 0; return Math.min(4000, 400 * Math.pow(2, a)); },
  /** Cache label that never presents a snapshot as live/fresh. */
  cacheLabel(fetchedAtMs, nowMs) {
    if (!Number.isFinite(fetchedAtMs) || fetchedAtMs <= 0) return "Not cached — needs a connection.";
    const ageMin = Math.max(0, Math.round(((nowMs || Date.now()) - fetchedAtMs) / 60000));
    if (ageMin < 1) return "Fetched just now; a snapshot, not live data.";
    if (ageMin < 60) return "Cached copy from " + ageMin + " min ago; a snapshot, not live data.";
    const h = Math.round(ageMin / 60);
    return "Cached copy from about " + h + (h === 1 ? " hour" : " hours") + " ago; may be stale — refresh when online.";
  },

  competitionsUrl() {
    return this.STATSBOMB_BASE + "/competitions.json";
  },

  matchesUrl(competitionId, seasonId) {
    return `${this.STATSBOMB_BASE}/matches/${competitionId}/${seasonId}.json`;
  },

  eventsUrl(matchId) {
    return `${this.STATSBOMB_BASE}/events/${matchId}.json`;
  },

  lineupsUrl(matchId) {
    return `${this.STATSBOMB_BASE}/lineups/${matchId}.json`;
  },

  parseCompetitions(json) {
    let arr;
    try {
      arr = JSON.parse(String(json || "").trim());
    } catch (_) {
      return [];
    }
    if (!Array.isArray(arr)) return [];
    return arr
      .filter((o) => o && o.competition_id && o.season_id && o.competition_name)
      .map((o) => ({
        competitionId: o.competition_id,
        seasonId: o.season_id,
        countryName: o.country_name || "",
        competitionName: o.competition_name,
        gender: o.competition_gender || "",
        youth: !!o.competition_youth,
        international: !!o.competition_international,
        seasonName: o.season_name || "",
        matchAvailable: o.match_available || "",
      }));
  },

  parseCatalogueMatches(json) {
    let arr;
    try {
      arr = JSON.parse(String(json || "").trim());
    } catch (_) {
      return [];
    }
    if (!Array.isArray(arr)) return [];
    return arr
      .filter((o) => o && o.match_id && o.home_team && o.home_team.home_team_name
        && o.away_team && o.away_team.away_team_name)
      .map((o) => ({
        matchId: o.match_id,
        date: o.match_date || "",
        kickOff: o.kick_off || "",
        competitionId: (o.competition && o.competition.competition_id) || 0,
        competitionName: (o.competition && o.competition.competition_name) || "",
        countryName: (o.competition && o.competition.country_name) || "",
        seasonId: (o.season && o.season.season_id) || 0,
        seasonName: (o.season && o.season.season_name) || "",
        homeTeam: o.home_team.home_team_name,
        awayTeam: o.away_team.away_team_name,
        homeTeamId: o.home_team.home_team_id || 0,
        awayTeamId: o.away_team.away_team_id || 0,
        homeManager: managerName(o.home_team),
        awayManager: managerName(o.away_team),
        referee: (o.referee && o.referee.name) || "",
        lastUpdated: o.last_updated || "",
        dataVersion: (o.metadata && o.metadata.data_version) || "",
        homeScore: o.home_score === null || o.home_score === undefined ? null : o.home_score,
        awayScore: o.away_score === null || o.away_score === undefined ? null : o.away_score,
        status: o.match_status || "",
        matchWeek: o.match_week || 0,
        stage: (o.competition_stage && o.competition_stage.name) || "",
        stadium: (o.stadium && o.stadium.name) || "",
        hasData: o.match_status === "available",
      }));
  },

  searchCatalogueMatches(all, query) {
    const tokens = this.tokens(query);
    return (all || []).filter((m) => m && typeof m === "object").filter((m) =>
      this.matchesAll(
        `${m.homeTeam} v ${m.awayTeam} ${m.date} ${m.competitionName} ${m.seasonName} ${m.stage} ${m.stadium} ${m.countryName || ""} ${m.referee || ""} ${m.homeManager || ""} ${m.awayManager || ""}`,
        tokens
      ));
  },

  // ---- fixture search (FixtureSearch) -------------------------------------------
  API_FOOTBALL_BASE: "https://v3.football.api-sports.io",
  API_FOOTBALL_DAILY_LIMIT: 100,
  FOOTBALL_DATA_BASE: "https://api.football-data.org/v4",
  FOOTBALL_DATA_PER_MINUTE: 10,

  parseApiFootball(json) {
    let root;
    try {
      root = JSON.parse(String(json || "").trim());
    } catch (_) {
      return [];
    }
    if (!root || !Array.isArray(root.response)) return [];
    return root.response
      .filter((item) => item && typeof item === "object")
      .map((item) => {
        const fx = item.fixture || {};
        const league = item.league || {};
        const teams = item.teams || {};
        const goals = item.goals || {};
        const dateTime = fx.date || "";
        const season = league.season ? String(league.season) : "";
        return {
          source: "api-football",
          sourceFixtureId: fx.id ? String(fx.id) : "",
          homeTeam: (teams.home && teams.home.name) || "",
          awayTeam: (teams.away && teams.away.name) || "",
          competition: league.name || "",
          season,
          stage: league.round || "",
          date: dateTime.length >= 10 ? dateTime.slice(0, 10) : "",
          homeScore: goals.home === null || goals.home === undefined ? null : goals.home,
          awayScore: goals.away === null || goals.away === undefined ? null : goals.away,
          finished:
            (fx.status && fx.status.short === "FT") ||
            (fx.status && fx.status.long === "Match Finished"),
          venue: (fx.venue && fx.venue.name) || "",
        };
      })
      .filter((f) => f.sourceFixtureId && f.sourceFixtureId !== "0" && f.homeTeam && f.awayTeam);
  },

  parseFootballData(json) {
    let root;
    try {
      root = JSON.parse(String(json || "").trim());
    } catch (_) {
      return [];
    }
    if (!root || !Array.isArray(root.matches)) return [];
    return root.matches
      .filter((item) => item && typeof item === "object")
      .map((item) => {
        const utcDate = item.utcDate || "";
        const score = item.score || {};
        const full = score.fullTime || {};
        const season = item.season || {};
        const start = season.startDate || "";
        return {
          source: "football-data.org",
          sourceFixtureId: item.id ? String(item.id) : "",
          homeTeam: (item.homeTeam && item.homeTeam.name) || "",
          awayTeam: (item.awayTeam && item.awayTeam.name) || "",
          competition: (item.competition && item.competition.name) || "",
          season: start.length >= 4 ? start.slice(0, 4) : "",
          stage: item.stage || "",
          date: utcDate.length >= 10 ? utcDate.slice(0, 10) : "",
          homeScore: full.home === null || full.home === undefined ? null : full.home,
          awayScore: full.away === null || full.away === undefined ? null : full.away,
          finished: item.status === "FINISHED",
          venue: "",
        };
      })
      .filter((f) => f.sourceFixtureId && f.sourceFixtureId !== "0" && f.homeTeam && f.awayTeam);
  },

  searchFixtures(all, query) {
    const tokens = this.tokens(query);
    return (all || []).filter((f) => f && typeof f === "object").filter((f) =>
      this.matchesAll(
        `${f.homeTeam} v ${f.awayTeam} ${f.date} ${f.competition} ${f.season} ${f.stage}`,
        tokens
      ));
  },

  // ---- YouTube video search (YouTubeVideoSearch) ---------------------------------
  YOUTUBE_QUOTA_SEARCH: 100,
  YOUTUBE_QUOTA_READ: 1,
  YOUTUBE_DAILY_QUOTA: 10000,
  YOUTUBE_MAX_AGE_MS: 30 * 24 * 60 * 60 * 1000,

  isValidVideoId(id) {
    return typeof id === "string" && /^[A-Za-z0-9_-]{11}$/.test(id);
  },

  parseVideoSearch(json, fetchedAtMs) {
    let root;
    try {
      root = JSON.parse(String(json || "").trim());
    } catch (_) {
      return [];
    }
    if (!root || !Array.isArray(root.items)) return [];
    return root.items
      .filter((item) => item && item.id && item.id.kind === "youtube#video"
        && this.isValidVideoId(item.id.videoId))
      .map((item) => {
        const s = item.snippet || {};
        return {
          youtubeId: item.id.videoId,
          title: s.title || "",
          channel: s.channelTitle || "",
          channelId: s.channelId || "",
          publishedAt: s.publishedAt || "",
          fetchedAtMs: fetchedAtMs || 0,
        };
      });
  },

  parseUploadsPlaylistId(json) {
    try {
      const root = JSON.parse(String(json || "").trim());
      const first = root && Array.isArray(root.items) ? root.items[0] : null;
      return (first && first.contentDetails && first.contentDetails.relatedPlaylists
        && first.contentDetails.relatedPlaylists.uploads) || "";
    } catch (_) {
      return "";
    }
  },

  videoExpired(fetchedAtMs, nowMs) {
    if (!Number.isFinite(fetchedAtMs) || fetchedAtMs <= 0) return true;
    const now = Number.isFinite(nowMs) ? nowMs : Date.now();
    return now - fetchedAtMs > this.YOUTUBE_MAX_AGE_MS;
  },

  quotaLeft(usedUnits) {
    const used = Number.isFinite(usedUnits) ? Math.max(0, usedUnits) : 0;
    return Math.max(0, this.YOUTUBE_DAILY_QUOTA - used);
  },

  // ---- 11footy (ElevenFooty) ------------------------------------------------------
  FOOTY_REPO: "github.com/fm-devlab/11footy-dataset",
  FOOTY_LICENCE:
    "11footy — CC BY-NC 4.0, credit \"11footy\". Personal use only; replace before any commercial publication.",
  FOOTY_MAX_ZIP_BYTES: 60 * 1024 * 1024,

  partDownloadUrl(tag, part) {
    return `https://github.com/fm-devlab/11footy-dataset/releases/download/${tag}/${part}.csv.zip`;
  },

  latestTag(releasesJson) {
    try {
      return JSON.parse(String(releasesJson || "").trim()).tag_name || "";
    } catch (_) {
      return "";
    }
  },

  /** Minimal CSV parser: comma-separated, double-quote quoting, doubled quotes, CRLF/LF. */
  parseCsv(csv) {
    const rows = [];
    if (!csv) return rows;
    let fields = [];
    let cur = "";
    let inQuotes = false;
    let i = 0;
    const n = csv.length;
    while (i < n) {
      const c = csv[i];
      if (inQuotes) {
        if (c === '"') {
          if (i + 1 < n && csv[i + 1] === '"') { cur += '"'; i += 2; }
          else { inQuotes = false; i++; }
        } else { cur += c; i++; }
      } else if (c === '"') { inQuotes = true; i++; }
      else if (c === ",") { fields.push(cur); cur = ""; i++; }
      else if (c === "\r") { i++; }
      else if (c === "\n") {
        fields.push(cur); cur = "";
        rows.push(fields); fields = []; i++;
        if (rows.length > 200000) break;
      } else { cur += c; i++; }
    }
    if (!inQuotes && (cur.length > 0 || fields.length > 0)) {
      fields.push(cur);
      rows.push(fields);
    }
    return rows;
  },

  csvCol(header, name) {
    if (!header) return -1;
    return header.findIndex((h) => String(h || "").trim() === name);
  },

  csvCell(row, idx) {
    if (!row || idx < 0 || idx >= row.length) return "";
    return String(row[idx] == null ? "" : row[idx]).trim();
  },

  parseFootyMatches(csv) {
    const rows = this.parseCsv(csv);
    if (!rows.length) return [];
    const h = rows[0];
    const id = this.csvCol(h, "match_id");
    const season = this.csvCol(h, "season_id");
    const code = this.csvCol(h, "competition_code");
    const comp = this.csvCol(h, "competition_name");
    const stage = this.csvCol(h, "stage");
    const date = this.csvCol(h, "local_date");
    const home = this.csvCol(h, "home_team_id");
    const away = this.csvCol(h, "away_team_id");
    const status = this.csvCol(h, "status");
    const hg = this.csvCol(h, "home_goals");
    const ag = this.csvCol(h, "away_goals");
    if (id < 0 || home < 0 || away < 0) return [];
    const num = (row, idx) => {
      const s = this.csvCell(row, idx);
      if (!s) return null;
      const v = Number(s);
      return Number.isFinite(v) ? v : null;
    };
    return rows.slice(1)
      .map((row) => ({
        matchId: this.csvCell(row, id),
        seasonId: this.csvCell(row, season),
        competitionCode: this.csvCell(row, code),
        competitionName: this.csvCell(row, comp),
        stage: this.csvCell(row, stage),
        date: this.csvCell(row, date),
        homeTeamId: this.csvCell(row, home),
        awayTeamId: this.csvCell(row, away),
        status: this.csvCell(row, status),
        homeGoals: num(row, hg),
        awayGoals: num(row, ag),
      }))
      .filter((m) => m.matchId && m.homeTeamId && m.awayTeamId)
      .map((m) => ({
        ...m,
        isResult: (m.status === "played" || m.status === "awarded")
          && m.homeGoals !== null && m.awayGoals !== null,
      }));
  },

  parseFootyShots(csv) {
    const rows = this.parseCsv(csv);
    if (!rows.length) return [];
    const h = rows[0];
    const col = (name) => this.csvCol(h, name);
    const id = col("shot_id");
    const match = col("match_id");
    const team = col("team_id");
    const player = col("player_id");
    const period = col("period");
    const minute = col("minute");
    const xm = col("x_m");
    const ym = col("y_m");
    const result = col("result");
    const situation = col("situation");
    const body = col("body_part");
    const xg = col("xg");
    if (id < 0 || match < 0) return [];
    const num = (row, idx) => {
      const s = this.csvCell(row, idx);
      if (!s) return null;
      const v = Number(s);
      return Number.isFinite(v) ? v : null;
    };
    return rows.slice(1)
      .map((row) => ({
        shotId: this.csvCell(row, id),
        matchId: this.csvCell(row, match),
        teamId: this.csvCell(row, team),
        playerId: this.csvCell(row, player),
        period: num(row, period) || 0,
        minute: num(row, minute) || 0,
        xM: num(row, xm),
        yM: num(row, ym),
        result: this.csvCell(row, result),
        situation: this.csvCell(row, situation),
        bodyPart: this.csvCell(row, body),
        xg: num(row, xg),
      }))
      .filter((s) => s.shotId && s.matchId);
  },

  /** Goals come ONLY from the shots table (result=goal); never invent a goal event. */
  footyGoalCount(shots) {
    return (Array.isArray(shots) ? shots : []).filter((s) => s && s.result === "goal").length;
  },

  footyScoreMismatch(match, shots) {
    if (!match || typeof match !== "object") return false;
    if (!Number.isFinite(match.homeGoals) || !Number.isFinite(match.awayGoals)) return false;
    const expected = match.homeGoals + match.awayGoals;
    return this.footyGoalCount(shots) !== expected;
  },
};

if (typeof module !== "undefined" && module.exports) module.exports = MatchSearch;
