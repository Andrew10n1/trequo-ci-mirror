#!/usr/bin/env python3
"""Lane heartbeat + CI-verdict watchdog for Trequo (no desktop, no sign-in).

Mechanism: plain JSON state files in one directory (default .watchdog/).
Each work lane touches its heartbeat file while alive; a push records its
timestamp; when the CI verdict lands it is recorded. `check` reports lanes
idle longer than the idle threshold (default 10 min) and a verdict still
pending longer than the verdict threshold (default 15 min) since the push.

Why this exists: the 2026-12-25 slowness audit found ~5h51m fully idle
after a CI verdict already existed and ~8h50m of 12h dead. A watchdog that
only runs when someone remembers to run it detects nothing, and a check
that reports OK on empty state detects less. So `check` is strict where
silence used to pass:

- `--expect-lane LANE` (repeatable): an expected lane with no heartbeat
  file alerts `lane_missing` instead of passing unseen. Wire the checker
  with the lanes that should be alive; a lane that never started, died
  before its first heartbeat, or wrote to the wrong directory is caught.
- `--require-state`: a missing state directory, or one with no heartbeat
  and no push record, alerts `state_missing` / `state_empty`.
- `--require-push`: no push record at all alerts `push_missing` (use once
  a push is supposed to have happened, so a forgotten `push` record can
  no longer hide an overdue verdict).
- Future timestamps (clock skew, a replayed/forged `--now`) alert
  `heartbeat_from_future` / `push_from_future` instead of silencing the
  lane/verdict clock for hours. Idle time is measured from
  min(updated_at, file mtime), so a fresh-looking timestamp in an old
  file still counts as stale.
- A verdict recorded for a different SHA than the recorded push alerts
  `verdict_sha_mismatch` and the verdict stays pending; a verdict older
  than the push alerts `verdict_stale`. Neither silently clears the clock.
- Every `check` stamps `watchdog-self.json` in the state dir (disable
  with `--no-self-heartbeat`). `--max-check-gap-minutes N` then alerts
  `watchdog_stale` when the previous check is older than N minutes, i.e.
  the cron/scheduler driving the watchdog was itself dead. The alert
  lands on the first check after the gap; pair it with an external
  scheduler (see docs/WATCHDOG.md) so that check actually happens.

Usage:
  python3 scripts/watchdog.py heartbeat --lane lane-c [--note "building"]
  python3 scripts/watchdog.py done      --lane lane-c
  python3 scripts/watchdog.py push      --sha <exact-head-sha>
  python3 scripts/watchdog.py verdict   [--sha <sha>]   # verdict received
  python3 scripts/watchdog.py check     [--idle-minutes 10] [--verdict-minutes 15]
                                        [--expect-lane lane-a --expect-lane lane-b]
                                        [--require-state] [--require-push]
                                        [--max-check-gap-minutes 12]
  python3 scripts/watchdog.py --check   # alias for the check subcommand

Heartbeat convention (full wiring in docs/WATCHDOG.md): a lane heartbeats
on start, at least every 2 minutes while working, and runs `done` when it
finishes. The integrator records `push` at push time and `verdict` when
the CI verdict is read. The checker runs every 5 minutes from cron / a
scheduled job on the same machine that hosts the state directory, with
`--expect-lane` for every lane that should be alive. Exit 1 means act
(kill/restart the lane, read the verdict), not just log.

Cron-ready one-liner (alert = non-zero exit + JSON on stdout, log it):
  */5 * * * * cd /path/to/tree && python3 scripts/watchdog.py check --dir .watchdog --require-state --max-check-gap-minutes 12 >> .watchdog/watchdog.log 2>&1
Lane loop heartbeat one-liner:
  while work; do python3 scripts/watchdog.py heartbeat --lane "$LANE" --dir .watchdog; sleep 120; done

State files: <dir>/heartbeat-<lane>.json {"lane","started_at","updated_at",
"note"}, <dir>/push.json {"sha","pushed_at","verdict_at","verdict_sha"},
<dir>/watchdog-self.json {"checked_at","ok","alert_count"}.
Timestamps are epoch seconds; --now accepts epoch seconds or ISO-8601 and
exists for tests / fake-clock injection (library functions take `now=`).

Exit codes: 0 = ok / action done, 1 = check found idle/missing lane(s),
an overdue/mismatched verdict, a stale watchdog, or corrupt state,
2 = usage / IO error. Stdlib only.
"""
import argparse
import json
import os
import re
import sys
import time
from datetime import datetime, timezone

LANE_RE = re.compile(r"^[A-Za-z0-9][A-Za-z0-9_.-]*$")
DEFAULT_IDLE_MINUTES = 10
DEFAULT_VERDICT_MINUTES = 15
# Timestamps further than this ahead of `now` are treated as broken state,
# not as freshness. Generous enough for ordinary clock skew between the
# lane host and the checker host.
FUTURE_SKEW_SECONDS = 120
SELF_FILE = "watchdog-self.json"


def parse_now(value):
    """Epoch seconds from a number, numeric string, or ISO-8601 string."""
    if value is None:
        return time.time()
    if isinstance(value, (int, float)) and not isinstance(value, bool):
        return float(value)
    text = str(value).strip()
    try:
        return float(text)
    except ValueError:
        pass
    dt = datetime.fromisoformat(text.replace("Z", "+00:00"))
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt.timestamp()


def _write_json(path, payload):
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    tmp = path + ".tmp"
    with open(tmp, "w", encoding="utf-8") as fh:
        json.dump(payload, fh, indent=2, sort_keys=True)
        fh.write("\n")
    os.replace(tmp, path)


def _read_json(path):
    with open(path, "r", encoding="utf-8") as fh:
        return json.load(fh)


def heartbeat_path(state_dir, lane):
    if not LANE_RE.match(lane or "") or ".." in lane:
        raise ValueError("invalid lane name: %r" % (lane,))
    return os.path.join(state_dir, "heartbeat-%s.json" % lane)


def heartbeat(state_dir, lane, now=None, note=None):
    """Stamp a lane heartbeat, preserving the first-seen `started_at`."""
    path = heartbeat_path(state_dir, lane)
    stamp = parse_now(now)
    started_at = stamp
    try:
        previous = _read_json(path)
        if isinstance(previous.get("started_at"), (int, float)):
            started_at = float(previous["started_at"])
        elif isinstance(previous.get("updated_at"), (int, float)):
            started_at = float(previous["updated_at"])
    except (OSError, ValueError, AttributeError):
        pass
    payload = {"lane": lane, "started_at": started_at,
               "updated_at": stamp, "note": note}
    _write_json(path, payload)
    return payload


def done(state_dir, lane):
    path = heartbeat_path(state_dir, lane)
    try:
        os.remove(path)
        return True
    except FileNotFoundError:
        return False


def record_push(state_dir, sha, now=None):
    if not sha or not str(sha).strip():
        raise ValueError("push requires a sha")
    payload = {"sha": str(sha).strip(), "pushed_at": parse_now(now),
               "verdict_at": None, "verdict_sha": None}
    _write_json(os.path.join(state_dir, "push.json"), payload)
    return payload


def record_verdict(state_dir, sha=None, now=None):
    path = os.path.join(state_dir, "push.json")
    try:
        payload = _read_json(path)
    except (OSError, ValueError):
        payload = {"sha": sha, "pushed_at": None}
    payload["verdict_at"] = parse_now(now)
    payload["verdict_sha"] = sha or payload.get("sha")
    _write_json(path, payload)
    return payload


def _summary(report):
    if report["ok"]:
        verdict = report["verdict"]
        state = "pending(%.1fm)" % verdict["pending_minutes"] \
            if verdict.get("pending") and "pending_minutes" in verdict \
            else ("pending" if verdict.get("pending") else "clear")
        return "OK lanes=%d verdict=%s" % (len(report["lanes"]), state)
    parts = []
    for alert in report["alerts"]:
        label = alert["type"]
        if alert.get("lane"):
            label += ":" + alert["lane"]
        if alert.get("idle_minutes") is not None:
            label += "(%.1fm)" % alert["idle_minutes"]
        elif alert.get("pending_minutes") is not None:
            label += "(%.1fm)" % alert["pending_minutes"]
        elif alert.get("gap_minutes") is not None:
            label += "(%.1fm)" % alert["gap_minutes"]
        parts.append(label)
    return "ALERT " + " ".join(parts)


def check(state_dir, now=None, idle_minutes=DEFAULT_IDLE_MINUTES,
          verdict_minutes=DEFAULT_VERDICT_MINUTES, expect_lanes=(),
          require_state=False, require_push=False,
          max_check_gap_minutes=None, self_heartbeat=True):
    """Return report dict; report['ok'] is False when anything is overdue.

    Defaults preserve the original behaviour (empty/absent state is OK)
    so existing callers do not break; the strict flags above are how the
    scheduled checker opts into catching silence. New alert types only
    fire on state that previously passed silently while being wrong
    (future timestamps, verdict SHA mismatch, stale verdict).
    """
    if idle_minutes is None or float(idle_minutes) <= 0:
        raise ValueError("idle_minutes must be positive")
    if verdict_minutes is None or float(verdict_minutes) <= 0:
        raise ValueError("verdict_minutes must be positive")
    if max_check_gap_minutes is not None and float(max_check_gap_minutes) <= 0:
        raise ValueError("max_check_gap_minutes must be positive")
    expected = []
    for lane in expect_lanes or ():
        heartbeat_path(state_dir, lane)  # validates the name
        if lane not in expected:
            expected.append(lane)

    now = parse_now(now)
    alerts, lanes = [], []
    state_exists = os.path.isdir(state_dir)
    if state_exists:
        names = sorted(n for n in os.listdir(state_dir)
                       if n.startswith("heartbeat-") and n.endswith(".json"))
    else:
        names = []
        if require_state:
            alerts.append({"type": "state_missing", "dir": state_dir})

    seen_lanes = set()
    for name in names:
        path = os.path.join(state_dir, name)
        file_lane = name[len("heartbeat-"):-len(".json")]
        try:
            data = _read_json(path)
            updated = float(data["updated_at"])
            lane = str(data.get("lane") or file_lane)
            mtime = os.path.getmtime(path)
        except (OSError, ValueError, KeyError, TypeError, AttributeError) as exc:
            alerts.append({"type": "corrupt_heartbeat", "file": path,
                           "lane": file_lane, "error": str(exc)})
            seen_lanes.add(file_lane)
            continue
        seen_lanes.add(lane)
        seen_lanes.add(file_lane)
        if lane != file_lane:
            alerts.append({"type": "lane_name_mismatch", "lane": lane,
                           "file": path, "file_lane": file_lane})
        # A fresh timestamp inside an old file (replay, forged --now, a
        # restored backup) must not read as fresh: idle is measured from
        # the older of the recorded stamp and the file's mtime. The skew
        # allowance keeps ordinary clock differences from false-alerting
        # when the two disagree only slightly.
        effective = min(updated, mtime + FUTURE_SKEW_SECONDS) \
            if updated > mtime + FUTURE_SKEW_SECONDS else updated
        idle_seconds = now - effective
        entry = {"lane": lane, "updated_at": updated,
                 "started_at": data.get("started_at"),
                 "file_mtime": round(mtime, 1),
                 "idle_seconds": round(idle_seconds, 1),
                 "idle_minutes": round(idle_seconds / 60.0, 2),
                 "note": data.get("note"),
                 "status": "idle" if idle_seconds > idle_minutes * 60 else "fresh"}
        lanes.append(entry)
        if updated > now + FUTURE_SKEW_SECONDS:
            entry["status"] = "future"
            alerts.append(dict(entry, type="heartbeat_from_future",
                               ahead_seconds=round(updated - now, 1)))
        elif idle_seconds > idle_minutes * 60:
            alerts.append(dict(entry, type="lane_idle",
                               threshold_minutes=idle_minutes))

    for lane in expected:
        if lane not in seen_lanes:
            alerts.append({"type": "lane_missing", "lane": lane,
                           "status": "missing"})

    verdict = {"pending": False}
    push_path = os.path.join(state_dir, "push.json")
    push_exists = os.path.exists(push_path)
    if push_exists:
        try:
            push = _read_json(push_path)
            pushed_at = push.get("pushed_at")
            verdict_at = push.get("verdict_at")
            sha = push.get("sha")
            verdict_sha = push.get("verdict_sha")
            mismatch = bool(verdict_at is not None and sha and verdict_sha
                            and str(verdict_sha) != str(sha))
            stale = bool(verdict_at is not None and pushed_at is not None
                         and float(verdict_at) < float(pushed_at))
            pending = verdict_at is None or mismatch or stale
            verdict = {"sha": sha, "pushed_at": pushed_at,
                       "verdict_at": verdict_at, "verdict_sha": verdict_sha,
                       "pending": pending}
            if pushed_at is not None and float(pushed_at) > now + FUTURE_SKEW_SECONDS:
                alerts.append({"type": "push_from_future", "sha": sha,
                               "ahead_seconds": round(float(pushed_at) - now, 1)})
            if mismatch:
                alerts.append({"type": "verdict_sha_mismatch", "sha": sha,
                               "verdict_sha": verdict_sha})
            if stale:
                alerts.append({"type": "verdict_stale", "sha": sha,
                               "pushed_at": pushed_at,
                               "verdict_at": verdict_at})
            if pending and pushed_at is not None:
                pending_seconds = now - float(pushed_at)
                verdict["pending_seconds"] = round(pending_seconds, 1)
                verdict["pending_minutes"] = round(pending_seconds / 60.0, 2)
                if pending_seconds > verdict_minutes * 60:
                    alerts.append({"type": "verdict_overdue", "sha": sha,
                                   "pending_minutes": verdict["pending_minutes"],
                                   "threshold_minutes": verdict_minutes})
        except (OSError, ValueError, TypeError, AttributeError) as exc:
            alerts.append({"type": "corrupt_push_state", "file": push_path,
                           "error": str(exc)})
    elif require_push:
        alerts.append({"type": "push_missing", "dir": state_dir})

    if require_state and state_exists and not names and not push_exists:
        alerts.append({"type": "state_empty", "dir": state_dir})

    # Watchdog self-staleness: read the previous stamp before writing ours.
    self_path = os.path.join(state_dir, SELF_FILE)
    previous_checked_at = None
    if state_exists and os.path.exists(self_path):
        try:
            previous_checked_at = float(_read_json(self_path)["checked_at"])
        except (OSError, ValueError, KeyError, TypeError, AttributeError) as exc:
            alerts.append({"type": "corrupt_watchdog_state", "file": self_path,
                           "error": str(exc)})
    if (max_check_gap_minutes is not None and previous_checked_at is not None
            and now - previous_checked_at > max_check_gap_minutes * 60):
        alerts.append({"type": "watchdog_stale",
                       "previous_checked_at": previous_checked_at,
                       "gap_minutes": round((now - previous_checked_at) / 60.0, 2),
                       "threshold_minutes": max_check_gap_minutes})

    report = {"ok": not alerts, "checked_at": now,
              "idle_threshold_minutes": idle_minutes,
              "verdict_threshold_minutes": verdict_minutes,
              "expected_lanes": expected,
              "previous_checked_at": previous_checked_at,
              "lanes": lanes, "verdict": verdict, "alerts": alerts}
    report["summary"] = _summary(report)

    # Stamp our own heartbeat so the next check can tell whether the
    # scheduler driving us died. Never create the state dir from a check
    # (that would mask state_missing) and never fail the check over it.
    report["self_heartbeat_written"] = False
    if self_heartbeat and state_exists:
        try:
            _write_json(self_path, {"checked_at": now, "ok": report["ok"],
                                    "alert_count": len(alerts),
                                    "summary": report["summary"]})
            report["self_heartbeat_written"] = True
        except OSError:
            pass
    return report


def main(argv=None):
    argv = list(sys.argv[1:] if argv is None else argv)
    if argv and argv[0] == "--check":
        argv[0] = "check"
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    sub = parser.add_subparsers(dest="command", required=True)

    def common(p):
        p.add_argument("--dir", default=".watchdog", help="state directory")
        p.add_argument("--now", help="epoch seconds or ISO-8601 (tests/fake clock)")

    p = sub.add_parser("heartbeat"); common(p)
    p.add_argument("--lane", required=True); p.add_argument("--note")
    p = sub.add_parser("done"); common(p); p.add_argument("--lane", required=True)
    p = sub.add_parser("push"); common(p); p.add_argument("--sha", required=True)
    p = sub.add_parser("verdict"); common(p); p.add_argument("--sha")
    p = sub.add_parser("check"); common(p)
    p.add_argument("--idle-minutes", type=float, default=DEFAULT_IDLE_MINUTES)
    p.add_argument("--verdict-minutes", type=float, default=DEFAULT_VERDICT_MINUTES)
    p.add_argument("--expect-lane", action="append", default=[],
                   help="lane that must have a heartbeat (repeatable)")
    p.add_argument("--require-state", action="store_true",
                   help="alert if the state dir is missing or empty")
    p.add_argument("--require-push", action="store_true",
                   help="alert if no push has been recorded")
    p.add_argument("--max-check-gap-minutes", type=float, default=None,
                   help="alert if the previous check is older than this")
    p.add_argument("--no-self-heartbeat", action="store_true",
                   help="do not stamp watchdog-self.json on check")
    args = parser.parse_args(argv)

    try:
        if args.command == "heartbeat":
            result = heartbeat(args.dir, args.lane, args.now, args.note)
        elif args.command == "done":
            result = {"lane": args.lane, "removed": done(args.dir, args.lane)}
        elif args.command == "push":
            result = record_push(args.dir, args.sha, args.now)
        elif args.command == "verdict":
            result = record_verdict(args.dir, args.sha, args.now)
        else:
            result = check(args.dir, args.now, args.idle_minutes,
                           args.verdict_minutes, expect_lanes=args.expect_lane,
                           require_state=args.require_state,
                           require_push=args.require_push,
                           max_check_gap_minutes=args.max_check_gap_minutes,
                           self_heartbeat=not args.no_self_heartbeat)
    except (OSError, ValueError) as exc:
        print("watchdog: %s" % exc, file=sys.stderr)
        return 2
    print(json.dumps(result, indent=2, sort_keys=True))
    if args.command == "check":
        return 0 if result["ok"] else 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
