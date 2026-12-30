"""Tests for watchdog.py idle/verdict detection (lane A: no-idle).

The original six watchdog tests live in test_proof_ledger.py and still
cover the basic fresh/idle/verdict/CLI contract; this file covers the
silence holes closed 2026-12-25: missing expected lanes, missing/empty
state, missing push record, future timestamps, verdict SHA mismatch and
stale verdicts, watchdog self-staleness, and summary output. Stdlib only,
fake clock throughout (t0 is in the past; file mtimes are real, which the
min(updated_at, mtime) rule handles by taking the recorded stamp).
"""
import io
import json
import os
import tempfile
import unittest
from contextlib import redirect_stdout

import watchdog


def alert_types(report):
    return [a["type"] for a in report["alerts"]]


class WatchdogStrict(unittest.TestCase):
    def setUp(self):
        self.dir = os.path.join(tempfile.mkdtemp(), "state")
        self.t0 = 1_700_000_000.0

    # --- silence: expected lane / state / push -------------------------
    def test_expected_lane_missing_alerts(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        report = watchdog.check(self.dir, now=self.t0 + 60,
                                expect_lanes=["lane-a", "lane-b"])
        self.assertFalse(report["ok"], report)
        self.assertEqual(alert_types(report), ["lane_missing"])
        self.assertEqual(report["alerts"][0]["lane"], "lane-b")
        self.assertIn("lane_missing:lane-b", report["summary"])

    def test_expected_lane_present_and_fresh_ok(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        report = watchdog.check(self.dir, now=self.t0 + 60,
                                expect_lanes=["lane-a", "lane-a"])
        self.assertTrue(report["ok"], report)
        self.assertEqual(report["expected_lanes"], ["lane-a"])
        self.assertTrue(report["summary"].startswith("OK lanes=1"))

    def test_expected_lane_done_then_missing_alerts(self):
        # A lane that finished must be dropped from --expect-lane by the
        # integrator; until then its absence is loud, not silent.
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        watchdog.done(self.dir, "lane-a")
        report = watchdog.check(self.dir, now=self.t0 + 60,
                                expect_lanes=["lane-a"])
        self.assertEqual(alert_types(report), ["lane_missing"])

    def test_require_state_missing_dir_alerts_and_is_not_created(self):
        report = watchdog.check(self.dir, now=self.t0, require_state=True)
        self.assertFalse(report["ok"])
        self.assertEqual(alert_types(report), ["state_missing"])
        self.assertFalse(os.path.exists(self.dir),
                         "check must not create the state dir it audits")
        self.assertFalse(report["self_heartbeat_written"])

    def test_require_state_empty_dir_alerts(self):
        os.makedirs(self.dir)
        report = watchdog.check(self.dir, now=self.t0, require_state=True)
        self.assertEqual(alert_types(report), ["state_empty"])

    def test_require_state_satisfied_by_push_only(self):
        watchdog.record_push(self.dir, "abc123", now=self.t0)
        report = watchdog.check(self.dir, now=self.t0 + 60, require_state=True)
        self.assertTrue(report["ok"], report)

    def test_default_check_still_ok_on_absent_state(self):
        # Backward compatibility: strictness is opt-in for the scheduler.
        self.assertTrue(watchdog.check(self.dir, now=self.t0)["ok"])

    def test_require_push_alerts_until_recorded(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        report = watchdog.check(self.dir, now=self.t0 + 60, require_push=True)
        self.assertEqual(alert_types(report), ["push_missing"])
        watchdog.record_push(self.dir, "abc123", now=self.t0 + 60)
        report = watchdog.check(self.dir, now=self.t0 + 120, require_push=True)
        self.assertTrue(report["ok"], report)

    def test_invalid_expected_lane_rejected(self):
        with self.assertRaises(ValueError):
            watchdog.check(self.dir, now=self.t0, expect_lanes=["../escape"])

    # --- future / replayed timestamps ----------------------------------
    def test_future_heartbeat_alerts_instead_of_silencing(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0 + 6 * 3600)
        report = watchdog.check(self.dir, now=self.t0)
        self.assertFalse(report["ok"])
        self.assertIn("heartbeat_from_future", alert_types(report))
        self.assertEqual(report["lanes"][0]["status"], "future")

    def test_small_clock_skew_tolerated(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0 + 60)
        self.assertTrue(watchdog.check(self.dir, now=self.t0)["ok"])

    def test_future_push_alerts(self):
        watchdog.record_push(self.dir, "abc123", now=self.t0 + 3600)
        report = watchdog.check(self.dir, now=self.t0)
        self.assertIn("push_from_future", alert_types(report))
        self.assertNotIn("verdict_overdue", alert_types(report))

    def test_fresh_stamp_in_old_file_counts_stale(self):
        # Replay/forgery shape: content claims t0, file mtime is t0-1h.
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        path = watchdog.heartbeat_path(self.dir, "lane-a")
        old = self.t0 - 3600
        os.utime(path, (old, old))
        report = watchdog.check(self.dir, now=self.t0)
        self.assertIn("lane_idle", alert_types(report))

    # --- verdict integrity ---------------------------------------------
    def test_verdict_for_wrong_sha_stays_pending_and_alerts(self):
        watchdog.record_push(self.dir, "aaa", now=self.t0)
        watchdog.record_verdict(self.dir, "bbb", now=self.t0 + 60)
        report = watchdog.check(self.dir, now=self.t0 + 120)
        self.assertFalse(report["ok"])
        self.assertEqual(alert_types(report), ["verdict_sha_mismatch"])
        self.assertTrue(report["verdict"]["pending"])

    def test_verdict_mismatch_eventually_also_overdue(self):
        watchdog.record_push(self.dir, "aaa", now=self.t0)
        watchdog.record_verdict(self.dir, "bbb", now=self.t0 + 60)
        report = watchdog.check(self.dir, now=self.t0 + 16 * 60)
        self.assertEqual(alert_types(report),
                         ["verdict_sha_mismatch", "verdict_overdue"])

    def test_stale_verdict_older_than_push_alerts(self):
        os.makedirs(self.dir)
        with open(os.path.join(self.dir, "push.json"), "w") as fh:
            json.dump({"sha": "aaa", "pushed_at": self.t0,
                       "verdict_at": self.t0 - 600, "verdict_sha": "aaa"}, fh)
        report = watchdog.check(self.dir, now=self.t0 + 60)
        self.assertIn("verdict_stale", alert_types(report))
        self.assertTrue(report["verdict"]["pending"])

    def test_matching_verdict_clears_as_before(self):
        watchdog.record_push(self.dir, "aaa", now=self.t0)
        watchdog.record_verdict(self.dir, "aaa", now=self.t0 + 60)
        report = watchdog.check(self.dir, now=self.t0 + 999 * 60)
        self.assertTrue(report["ok"], report)
        self.assertFalse(report["verdict"]["pending"])

    # --- watchdog self-staleness ---------------------------------------
    def test_check_stamps_self_heartbeat(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        report = watchdog.check(self.dir, now=self.t0 + 60)
        self.assertTrue(report["self_heartbeat_written"])
        with open(os.path.join(self.dir, watchdog.SELF_FILE)) as fh:
            stamp = json.load(fh)
        self.assertEqual(stamp["checked_at"], self.t0 + 60)
        self.assertTrue(stamp["ok"])

    def test_dead_scheduler_gap_alerts_on_next_check(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        watchdog.check(self.dir, now=self.t0,
                       max_check_gap_minutes=12)
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0 + 3600)
        report = watchdog.check(self.dir, now=self.t0 + 3600,
                                max_check_gap_minutes=12)
        self.assertEqual(alert_types(report), ["watchdog_stale"])
        self.assertEqual(report["alerts"][0]["gap_minutes"], 60.0)

    def test_regular_cadence_no_stale_alert(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        for step in range(4):
            watchdog.heartbeat(self.dir, "lane-a", now=self.t0 + step * 300)
            report = watchdog.check(self.dir, now=self.t0 + step * 300,
                                    max_check_gap_minutes=12)
            self.assertTrue(report["ok"], report)

    def test_no_self_heartbeat_opt_out(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        report = watchdog.check(self.dir, now=self.t0, self_heartbeat=False)
        self.assertFalse(report["self_heartbeat_written"])
        self.assertFalse(os.path.exists(
            os.path.join(self.dir, watchdog.SELF_FILE)))

    def test_corrupt_self_state_alerts(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        with open(os.path.join(self.dir, watchdog.SELF_FILE), "w") as fh:
            fh.write("not json")
        report = watchdog.check(self.dir, now=self.t0)
        self.assertIn("corrupt_watchdog_state", alert_types(report))

    # --- heartbeat bookkeeping -----------------------------------------
    def test_heartbeat_preserves_started_at(self):
        first = watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        second = watchdog.heartbeat(self.dir, "lane-a", now=self.t0 + 600,
                                    note="still going")
        self.assertEqual(first["started_at"], self.t0)
        self.assertEqual(second["started_at"], self.t0)
        self.assertEqual(second["updated_at"], self.t0 + 600)
        report = watchdog.check(self.dir, now=self.t0 + 660)
        self.assertEqual(report["lanes"][0]["started_at"], self.t0)
        self.assertEqual(report["lanes"][0]["status"], "fresh")

    def test_lane_name_mismatch_alerts(self):
        os.makedirs(self.dir)
        with open(os.path.join(self.dir, "heartbeat-lane-a.json"), "w") as fh:
            json.dump({"lane": "lane-b", "updated_at": self.t0}, fh)
        report = watchdog.check(self.dir, now=self.t0 + 60)
        self.assertIn("lane_name_mismatch", alert_types(report))

    def test_nonpositive_thresholds_rejected(self):
        for kwargs in ({"idle_minutes": 0}, {"verdict_minutes": -1},
                       {"max_check_gap_minutes": 0}):
            with self.assertRaises(ValueError, msg=str(kwargs)):
                watchdog.check(self.dir, now=self.t0, **kwargs)

    # --- CLI ------------------------------------------------------------
    def test_cli_strict_flags_and_exit_codes(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        buf = io.StringIO()
        with redirect_stdout(buf):
            rc = watchdog.main(["check", "--dir", self.dir,
                                "--now", str(self.t0 + 60),
                                "--expect-lane", "lane-a",
                                "--expect-lane", "lane-b",
                                "--require-state", "--require-push",
                                "--max-check-gap-minutes", "12"])
        self.assertEqual(rc, 1)
        report = json.loads(buf.getvalue())
        self.assertEqual(sorted(alert_types(report)),
                         ["lane_missing", "push_missing"])
        with redirect_stdout(io.StringIO()):
            rc = watchdog.main(["check", "--dir", self.dir,
                                "--now", str(self.t0 + 60),
                                "--expect-lane", "lane-a",
                                "--idle-minutes", "0"])
        self.assertEqual(rc, 2)


if __name__ == "__main__":
    unittest.main()
