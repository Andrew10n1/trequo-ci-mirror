#!/usr/bin/env python3
"""Semaphore multi-line commands must not mask gate failures.

Regression: f1704229 android job passed while visual_compare printed
RESULT: FAIL, because the shots/visual command was a multi-line shell
script without `set -e` and later `ls`/`sha256sum` commands succeeded,
so the step exit code was 0. Every multi-line command in
.semaphore/semaphore.yml must therefore start with `set -e`
(epilogue best-effort artifact pushes are single-line `|| true`).
"""
import os
import re
import subprocess
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
YML = os.path.join(ROOT, ".semaphore", "semaphore.yml")


def multiline_commands(text):
    """Yield (lineno, first_line) for commands spanning multiple lines.

    A command starts at a `- '...` or `- "...` list item whose closing
    quote is not on the same line, or whose double-quoted body contains
    literal \\n escapes.
    """
    lines = text.splitlines()
    for i, line in enumerate(lines):
        m = re.match(r"^(\s*)- (['\"])(.*)$", line)
        if not m:
            continue
        quote, body = m.group(2), m.group(3)
        if quote == "'" and "'" not in body:
            yield i + 1, body
        elif quote == '"' and "\\n" in body and not body.rstrip().endswith('"'):
            yield i + 1, body
        elif quote == '"' and "\\n" in body:
            yield i + 1, body


class SemaphoreGateMaskingTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with open(YML) as f:
            cls.text = f.read()

    def test_every_multiline_command_starts_with_set_e(self):
        cmds = list(multiline_commands(self.text))
        self.assertGreaterEqual(len(cmds), 10, cmds)
        for lineno, first in cmds:
            self.assertTrue(
                first.startswith("set -e"),
                "semaphore.yml:%d multi-line command masks failures "
                "(must start with set -e): %r" % (lineno, first[:80]))

    def test_visual_compare_command_is_fail_fast(self):
        idx = self.text.index("visual_compare.py compare")
        start = self.text.rindex("- '", 0, idx)
        block = self.text[start:idx]
        self.assertIn("set -e", block.splitlines()[0])

    def test_set_e_actually_propagates_failure(self):
        r = subprocess.run(
            ["bash", "-c", "set -e\nfalse\necho masked"],
            capture_output=True, text=True)
        self.assertNotEqual(r.returncode, 0)
        self.assertNotIn("masked", r.stdout)


    def test_free_speed_invariants(self):
        # cache split: no whole-~/.gradle store, unique build-cache key
        self.assertNotIn("cache store gradle-$(", self.text)
        self.assertIn("gradle-buildcache-main-$SEMAPHORE_WORKFLOW_NUMBER", self.text)
        self.assertIn("cache restore gradle-buildcache-main-", self.text)
        # daemon reuse
        self.assertNotIn("time ./gradlew", self.text)  # ci-gradle --no-daemon
        self.assertIn("./gradlew --stop", self.text)
        # artifact dedupe: epilogue-only workflow pushes, no job-scope dupes
        self.assertNotIn("artifact push job android/app/build/shots", self.text)
        self.assertEqual(self.text.count("artifact push workflow /tmp/trequo-shots --force"), 2)  # in-job early + epilogue
        self.assertEqual(self.text.count("artifact push workflow /tmp/trequo-shots.tar.gz"), 2)
        # shots published before visual_compare can fail the block
        self.assertLess(self.text.index("artifact push workflow /tmp/trequo-shots.tar.gz"), self.text.index("visual_compare.py compare"))
        # epilogue always uploads, even with zero renders (no dir guard)
        self.assertIn("mkdir -p android/app/build/shots; echo", self.text)
        self.assertNotIn("if [ -d android/app/build/shots ]", self.text)
        # fail_fast must not stop android on main before shots upload
        self.assertIn('when: "branch != \'main\'"', self.text)
        self.assertEqual(self.text.count("artifact push workflow /tmp/trequo-apk"), 1)
        # emulator shards: both present, union is full suite
        # (via run-connected-shard.sh, which passes trequoShard=<n>)
        self.assertIn("bash scripts/run-connected-shard.sh 0", self.text)
        self.assertIn("bash scripts/run-connected-shard.sh 1", self.text)

    def test_shard_reports_per_shard_numtests(self):
        # Regression: shards reported numtests=11 (full suite) while
        # running only 9/3 tests, so AGP marked the instrumentation
        # run incomplete. Per-shard totals + sequential current pin.
        path = os.path.join(
            ROOT, "android/app/src/androidTest/java/com/pitchcraft/"
            "coach/TrequoVideoInstrumentation.java")
        with open(path) as f:
            java = f.read()
        # Totals derived from inShard, never hardcoded: a new check
        # must not desync numtests from tests actually reported.
        self.assertIn("for (int i = 1; i <= total; i++) if (inShard(i)) n++;",
                      java)
        self.assertNotIn("shard == 0 ? 9 : shard == 1 ? 3", java)
        # Mirror inShard over the declared total: shard 0 = checks
        # 1-9, shard 1 = checks 9-12 (check12 flip-walk), unsharded = all.
        total = int(re.search(r"final int total = (\d+);", java).group(1))
        def in_shard(shard, n):
            return shard < 0 or n == 9 or (n <= 8 if shard == 0 else n >= 10)
        counts = [sum(in_shard(s, n) for n in range(1, total + 1))
                  for s in (0, 1, -1)]
        self.assertEqual(counts, [9, 4, total])
        self.assertIn('b.putInt("current", ++reported)', java)
        self.assertIn('b.putInt("numtests", shardTotal(total))', java)
        self.assertNotIn('b.putInt("numtests", total)', java)

    def test_emulator_device_lost_recovery(self):
        # Regression: shard 1 lost the emulator mid-auditSearch
        # ("device not found", check 11) -- infrastructure death with
        # no assertion verdict. Both shards must run through the
        # wrapper that retries ONCE only on device-lost, after adb
        # restart + boot wait; assertion failures never retry.
        self.assertEqual(
            self.text.count("bash scripts/run-connected-shard.sh"), 2)
        self.assertNotIn(
            "./gradlew connectedDebugAndroidTest "
            "-Pandroid.testInstrumentationRunnerArguments", self.text)
        # Pinned port + bounded memory/cores (Gradle daemon is -Xmx2g;
        # an unbounded emulator beside it invites host OOM device loss)
        self.assertEqual(self.text.count(
            "emulator -avd trequo -port 5554 -memory 2048 -cores 2"), 2)
        # Epilogue keeps device/emulator-log evidence on failure
        self.assertIn("tail -80 /tmp/emulator.log", self.text)
        # Epilogue diagnostics never fail the job (312063e3: shard
        # passed on rerun, emulator segfaulted, logcat epilogue
        # failed the job): no adb pipes, serial pinned, bounded
        # artifact push, commands end in true.
        self.assertIn("adb -s emulator-5554 logcat", self.text)
        self.assertNotIn("adb logcat -d -s TrequoAudit:I '*:S' "
                         "2>/dev/null | tail", self.text)
        self.assertIn("timeout -k 5 120 artifact push job", self.text)
        with open(os.path.join(
                ROOT, "scripts/run-connected-shard.sh")) as f:
            script = f.read()
        self.assertIn("device .*not found", script)
        self.assertIn("killed activity", script)
        self.assertIn("adb kill-server", script)
        self.assertIn("wait_booted", script)
        # Adb restart cannot recover a dead emulator process: the
        # wrapper must relaunch it with the same pinned args, or a
        # qemu/host-OOM death exits the shard with no verdict.
        self.assertIn("relaunch_emulator", script)
        self.assertIn(
            '"$emu" -avd trequo -port 5554 -memory 2048 -cores 2',
            script)
        self.assertIn("recover_device", script)
        # Exactly one rerun: two run_shard invocations total
        # (initial + recovery), no retry loop.
        self.assertEqual(script.count("\nrun_shard\n"), 2)
        self.assertNotIn("while", script)
        # Residual hardening: serial pinned to the -port 5554 emulator
        # for every device op and for AGP device selection.
        self.assertIn('SERIAL="emulator-5554"', script)
        self.assertIn('export ANDROID_SERIAL="$SERIAL"', script)
        self.assertIn('adb -s "$SERIAL" wait-for-device', script)
        self.assertNotIn("adb shell getprop", script)
        # Assertion verdict vetoes recovery on every path; gradle
        # timeout/kill exits recover only as infra (no assertion).
        self.assertIn("assertion_verdict", script)
        self.assertIn("AssertionError|ComparisonFailure", script)
        self.assertIn('[ "$code" -ne 124 ] && [ "$code" -ne 137 ]',
                      script)
        # Bounded daemon stop before the single rerun; widened
        # infra-only phrasings stay transport/daemon scoped.
        self.assertIn('timeout -k 5 "$cap" ./gradlew --stop', script)
        for phrase in ("INSTRUMENTATION_ABORTED",
                       "ShellCommandUnresponsiveException",
                       "cannot connect to daemon",
                       "device unauthorized"):
            self.assertIn(phrase, script)
        # Hang after pass (6fd8a2ad): gradlew piped into tee hangs
        # past a green verdict -- timeout bounds gradlew only and a
        # background child inheriting the pipe stdout blocks tee
        # EOF. Output redirects to the log file, stdin is closed,
        # and a 124/137 stall after BUILD SUCCESSFUL (no assertion
        # verdict, no BUILD FAILED) accepts the printed pass
        # instead of rerunning a shard that already passed.
        self.assertNotIn("| tee", script)
        self.assertNotIn("PIPESTATUS", script)
        self.assertIn('>"$log" 2>&1 </dev/null', script)
        self.assertIn("passed_before_stall", script)
        self.assertIn('grep -q "BUILD SUCCESSFUL"', script)
        self.assertIn('grep -q "BUILD FAILED"', script)


    def test_speed_continue_invariants(self):
        # Android split: three parallel blocks, all main-only, no deps
        # (fail_fast is main-exempt, pinned above, so a red shots block
        # cannot cancel core proof).
        for block in ("- name: android\n", "- name: android-release-lint\n",
                      "- name: shots-visual\n", "- name: fast-gates\n",
                      "- name: emulator-kvm-probe\n"):
            self.assertIn(block, self.text)
        self.assertEqual(len(re.findall(r"(?m)^  dependencies: \[\]$", self.text)), 5)
        self.assertEqual(self.text.count('when: "branch = \'main\'"'), 4)
        # Each Gradle proof task runs exactly once across the split
        # (assembleDebugAndroidTest only in the two emulator jobs,
        # which build it on the same SHA; lessonvisual harness moved
        # to fast-gates preflight, not dropped).
        self.assertEqual(self.text.count("testDebugUnitTest assembleDebug"), 1)
        self.assertEqual(self.text.count("ci-gradle.sh release -- assembleRelease"), 1)
        self.assertEqual(self.text.count("ci-gradle.sh lint -- lintDebug"), 1)
        self.assertEqual(self.text.count("ci-gradle.sh shots -- shotsTest"), 1)
        self.assertEqual(
            self.text.count("assembleDebug assembleDebugAndroidTest"), 2)
        self.assertNotIn("run-tests.sh", self.text)
        self.assertEqual(self.text.count("visual_compare.py compare"), 1)
        self.assertEqual(self.text.count("lint_ratchet.py"), 1)
        # Cache stores: only android core stores Gradle/Robolectric
        # (release/shots/emulator restore-only, no same-key race).
        self.assertEqual(
            self.text.count("cache store gradle-buildcache-main-"), 1)
        self.assertEqual(self.text.count("cache store robolectric-"), 1)
        self.assertEqual(self.text.count("cache store gradle-modules-"), 1)
        # Fast-gates: canonical parallel preflight, not serial list;
        # dup + security-scan caches restored and epilogue-stored.
        self.assertIn("time timeout -k 10 900 python3 scripts/preflight.py --full", self.text)
        self.assertNotIn("npm run check", self.text)
        self.assertIn("timeout -k 5 120 cache restore sec-scan- || true", self.text)
        self.assertIn("cache store sec-scan-$SEMAPHORE_WORKFLOW_NUMBER",
                      self.text)
        self.assertIn("TREQUO_SEC_CACHE=$HOME/.cache/trequo-sec", self.text)
        # Emulator SDK overlay: shared base + bin/image overlays, no
        # second full SDK copy under the old emu34 key.
        self.assertNotIn("api36-bt36-emu34", self.text)
        self.assertEqual(self.text.count("cache restore android-sdk-emu-bin-34"), 2)
        self.assertEqual(
            self.text.count("cache restore android-sdk-emu-image-34"), 2)
        # Per-command timing so the next run measures, not estimates.
        self.assertEqual(self.text.count("bash scripts/ci-gradle.sh"), 6)
        # Bounded downloads/installs (2026-12-26): curl was -sL only
        # -- an HTTP error body was saved as the JDK/SDK archive and
        # a stalled connection hung the job unbounded. Every curl
        # fails on HTTP error, retries, and is time-bounded; every
        # sdkmanager install is timeout-bounded. No bare forms left.
        self.assertNotIn("curl -sL", self.text)
        self.assertEqual(self.text.count(
            "curl -fsSL --retry 3 --retry-delay 5 "
            "--connect-timeout 20 --max-time 300 "
            "--retry-max-time 300"), 11)
        self.assertEqual(self.text.count(
            "timeout -k 10 900 sdkmanager"), 5)
        self.assertEqual(self.text.count(
            "timeout -k 10 300 sdkmanager --licenses"), 5)
        self.assertNotIn("\nsdkmanager", self.text)
        self.assertNotIn("900 ./gradlew", self.text)
        # Timeout stacking (2026-12-26, 4377dcc CI timed out): no
        # execution_time_limit existed, so the 60-min platform kill
        # was the only bound while caps summed past it. Explicit
        # pipeline + per-job limits, pip bounded, boot check cannot
        # hard-fail before shard recovery, shard script has one
        # global deadline. Limits stay ~3x measured green durations.
        self.assertEqual(self.text.count("execution_time_limit:"), 7)
        for mins in ("minutes: 55", "minutes: 20"):
            self.assertEqual(self.text.count(mins), 1)
        self.assertEqual(self.text.count("minutes: 25"), 3)
        self.assertEqual(self.text.count("minutes: 50"), 2)
        self.assertNotIn("1800 ./gradlew", self.text)
        self.assertEqual(self.text.count(
            "pip install --break-system-packages -q "
            "--timeout 30 --retries 3"), 3)
        self.assertEqual(self.text.count(
            "timeout -k 5 60 adb wait-for-device || true"), 2)
        self.assertNotIn("seq 1 60", self.text)
        with open(os.path.join(
                ROOT, "scripts/run-connected-shard.sh")) as f:
            script = f.read()
        self.assertIn("BUDGET=1200", script)
        self.assertIn("wait_booted 300", script)
        self.assertIn("wait_booted 120", script)
        self.assertIn("wait_booted 60", script)
        self.assertIn('pgrep -f "emulator.*-avd trequo"', script)
        self.assertIn('timeout -k 30 "$cap" ./gradlew', script)
        # Hang-after-verdict residual (4377dcc STOPPED ~30min):
        # ci-gradle --no-daemon + redirect-to-log, cache/artifact
        # ops bounded, epilogue pushes cannot fail/hang the job.
        self.assertEqual(self.text.count("timeout -k 5 180 artifact push"), 10)
        self.assertEqual(self.text.count("artifact push"), 11)
        self.assertGreaterEqual(self.text.count("timeout -k 5 120 cache "), 40)
        self.assertNotIn("timeout -k 5 300 cache ", self.text)
        self.assertIn("./gradlew --no-daemon -PtrequoEmulatorAbi connectedDebugAndroidTest", script)
        with open(os.path.join(ROOT, "scripts/ci-gradle.sh")) as f:
            cg = f.read()
        self.assertIn("--no-daemon", cg)
        self.assertIn('>"$log" 2>&1 </dev/null', cg)
        self.assertIn("TREQUO_GRADLE_TIMEOUT:-900", cg)

class HangHardeningTest(unittest.TestCase):
    """Lane D 2026-12-26: every wait bounded, verdicts preserved.

    Static pins for the yml/script bounds plus stub executions
    proving the bounds fire and failures still propagate (a bound
    that masks a real failure as a pass would be a weakening).
    """

    @classmethod
    def setUpClass(cls):
        with open(YML) as f:
            cls.text = f.read()
        with open(os.path.join(ROOT, "scripts",
                               "run-connected-shard.sh")) as f:
            cls.shard = f.read()
        with open(os.path.join(ROOT, "scripts", "ci-gradle.sh")) as f:
            cls.ci_gradle = f.read()

    def test_adb_server_redirected_and_epilogue_kills(self):
        # Both emulator jobs start the server with redirected fds
        # before any other adb use; shard script does the same at
        # entry and on recovery restart.
        self.assertEqual(self.text.count(
            "timeout -k 5 30 adb start-server </dev/null "
            ">>/tmp/adb-server.log 2>&1 || true"), 2)
        self.assertEqual(self.shard.count(
            "timeout -k 5 30 adb start-server </dev/null "
            ">>/tmp/adb-server.log 2>&1 || true"), 2)
        # No bare start-server left anywhere.
        self.assertNotIn("adb start-server || true", self.text)
        self.assertNotIn("adb start-server || true", self.shard)
        # Epilogue kills emulator + adb server after diagnostics,
        # diagnostics-only (|| true), bracket avoids pkill self-match.
        self.assertIn("adb -s emulator-5554 emu kill", self.text)
        self.assertIn("adb kill-server", self.text)
        self.assertIn("pkill -f 'emulator.*-avd [t]requo'", self.text)
        self.assertLess(self.text.index("adb -s emulator-5554 logcat"),
                        self.text.index("emu kill"))

    def test_previously_unbounded_commands_wrapped(self):
        self.assertEqual(self.text.count(
            "timeout -k 5 60 sem-version node 22 || true"), 5)
        self.assertEqual(self.text.count(
            "timeout -k 5 60 sem-version java 21 || true"), 6)
        self.assertNotIn("\n      - sem-version", self.text)
        self.assertEqual(self.text.count(
            "timeout -k 5 300 python3 -m pip install"), 3)
        self.assertEqual(self.text.count(
            "timeout -k 5 120 tar -xzf /tmp/jdk21.tar.gz"), 6)
        self.assertEqual(self.text.count(
            "timeout -k 5 120 tar -czf"), 3)
        self.assertEqual(self.text.count(
            "timeout -k 5 120 unzip -q"), 5)
        # Python gates: main failures propagate (no || true on the
        # deciding gates), contact sheet bounded in both places.
        self.assertIn("timeout -k 5 120 python3 "
                      "scripts/lint_ratchet.py", self.text)
        self.assertIn("timeout -k 5 300 python3 "
                      "scripts/visual_evidence_gate.py", self.text)
        self.assertIn("timeout -k 5 300 python3 "
                      "scripts/visual_compare.py compare", self.text)
        self.assertEqual(self.text.count(
            "timeout -k 5 180 python3 "
            "scripts/render_contact_sheet.py"), 3)
        self.assertIn("--min-count 130", self.text)
        # Fast-gates overall preflight bound; cache ops tightened.
        self.assertIn("time timeout -k 10 900 python3 "
                      "scripts/preflight.py --full", self.text)
        self.assertNotIn("timeout -k 5 300 cache ", self.text)
        # Shots epilogue artifact pushes cannot fail a decided job:
        # every epilogue push line ends in || true.
        for line in self.text.splitlines():
            if "shots=$(ls" in line or (
                    "trequo-visual-diffs" in line
                    and line.strip().startswith("- 'mkdir")):
                self.assertIn("artifact push workflow "
                              "/tmp/trequo-shots.tar.gz --force || true"
                              if "shots=$(ls" in line else
                              "artifact push workflow "
                              "/tmp/trequo-visual-diffs --force || true",
                              line)
                self.assertNotIn("--force; timeout", line)
                self.assertNotIn("--force; rm", line)

    def test_shard_budget_and_cap_floor(self):
        self.assertIn("BUDGET=1200", self.shard)
        self.assertNotIn('[ "$cap" -lt 60 ] && cap=60', self.shard)
        self.assertIn('if [ "$cap" -lt 60 ]; then', self.shard)
        self.assertIn(': >"$log"', self.shard)
        # Assertion veto / passed-before-stall / one rerun intact.
        self.assertIn("assertion_verdict", self.shard)
        self.assertIn("passed_before_stall", self.shard)
        self.assertEqual(self.shard.count("\nrun_shard\n"), 2)

    def test_timeout_bound_fires_as_124(self):
        r = subprocess.run(["timeout", "-k", "1", "1", "sleep", "5"],
                           capture_output=True, text=True, timeout=20)
        self.assertEqual(r.returncode, 124)

    def _stub_tree(self, budget=None):
        import shutil
        import tempfile
        tmp = tempfile.mkdtemp(prefix="trequo-stub-")
        self.addCleanup(shutil.rmtree, tmp, True)
        os.makedirs(os.path.join(tmp, "scripts"))
        os.makedirs(os.path.join(tmp, "android"))
        os.makedirs(os.path.join(tmp, "bin"))
        os.makedirs(os.path.join(tmp, "sdk", "emulator"))
        shard = self.shard
        if budget is not None:
            shard = shard.replace("BUDGET=1200", "BUDGET=%d" % budget)
        with open(os.path.join(tmp, "scripts",
                               "run-connected-shard.sh"), "w") as f:
            f.write(shard)
        shutil.copy(os.path.join(ROOT, "scripts", "ci-gradle.sh"),
                    os.path.join(tmp, "scripts", "ci-gradle.sh"))
        def exe(path, body):
            with open(path, "w") as f:
                f.write(body)
            os.chmod(path, 0o755)
        exe(os.path.join(tmp, "bin", "adb"),
            "#!/bin/sh\ncase \"$*\" in *getprop*) echo 1;; "
            "*devices*) echo emulator-5554;; esac\nexit 0\n")
        exe(os.path.join(tmp, "sdk", "emulator", "emulator"),
            "#!/bin/sh\nexit 0\n")
        exe(os.path.join(tmp, "android", "gradlew"),
            "#!/bin/sh\n"
            "case \"$*\" in *--stop*) exit 0;; esac\n"
            "echo run >> \"$STUB_COUNT\"\n"
            "n=$(wc -l < \"$STUB_COUNT\")\n"
            "case \"$STUB_MODE\" in\n"
            " assertion) echo 'device not found'; "
            "echo AssertionError; exit 3;;\n"
            " passed-stall) echo 'BUILD SUCCESSFUL'; exit 124;;\n"
            " infra-then-pass) if [ \"$n\" -eq 1 ]; then "
            "echo 'device not found'; exit 1; fi; "
            "echo 'BUILD SUCCESSFUL'; exit 0;;\n"
            " fail) echo stub-fail; exit 7;;\n"
            " *) echo 'BUILD SUCCESSFUL'; exit 0;;\n"
            "esac\n")
        env = dict(os.environ, PATH=os.path.join(tmp, "bin")
                   + os.pathsep + os.environ["PATH"],
                   ANDROID_HOME=os.path.join(tmp, "sdk"),
                   HOME=tmp, SEMAPHORE_WORKFLOW_NUMBER="1",
                   STUB_COUNT=os.path.join(tmp, "count"))
        return tmp, env

    def _run_shard_stub(self, mode, budget=None):
        tmp, env = self._stub_tree(budget=budget)
        env["STUB_MODE"] = mode
        r = subprocess.run(
            ["bash", "scripts/run-connected-shard.sh", "0"],
            cwd=tmp, env=env, capture_output=True, text=True,
            timeout=60)
        count = 0
        if os.path.exists(env["STUB_COUNT"]):
            with open(env["STUB_COUNT"]) as f:
                count = len(f.read().splitlines())
        return r, count

    def test_shard_assertion_vetoes_recovery(self):
        r, count = self._run_shard_stub("assertion")
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)
        self.assertEqual(count, 1)

    def test_shard_passed_before_stall_accepted(self):
        r, count = self._run_shard_stub("passed-stall")
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual(count, 1)

    def test_shard_infra_failure_reruns_once(self):
        r, count = self._run_shard_stub("infra-then-pass")
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual(count, 2)

    def test_shard_cap_floor_removed(self):
        # 5s budget: run_shard must not run gradle at all (old floor
        # forced a 60s cap) and must surface the 124 infra exit.
        r, count = self._run_shard_stub("pass", budget=5)
        self.assertEqual(r.returncode, 124, r.stdout + r.stderr)
        self.assertEqual(count, 0)
        self.assertIn("not run", r.stdout)

    def test_ci_gradle_override_clamped_and_failure_propagates(self):
        tmp, env = self._stub_tree()
        for value, bound in (("99999", "900"), ("10", "60"),
                             ("garbage", "900"), ("300", "300")):
            r = subprocess.run(
                ["bash", "scripts/ci-gradle.sh", "t", "--",
                 "assembleDebug"],
                cwd=tmp, env=dict(env, STUB_MODE="pass",
                                  TREQUO_GRADLE_TIMEOUT=value),
                capture_output=True, text=True, timeout=60)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertIn("bound=%ss" % bound, r.stdout)
        r = subprocess.run(
            ["bash", "scripts/ci-gradle.sh", "t", "--",
             "assembleDebug"],
            cwd=tmp, env=dict(env, STUB_MODE="fail"),
            capture_output=True, text=True, timeout=60)
        self.assertEqual(r.returncode, 7, r.stdout + r.stderr)

    def test_flip_walk_evidence_and_infra_veto(self):
        # Run80: AUDIT-FLIP lived only in logcat (never reached the
        # job log) and activity-death AssertionError vetoed the
        # device-lost rerun. Pins: evidence file + EN/DE walk +
        # InfraFailure in instrumentation, evidence dump in the
        # shard script, both shards always run on Sengi.
        def read(*parts):
            with open(os.path.join(ROOT, *parts)) as f:
                return f.read()
        java = read("android", "app", "src", "androidTest", "java",
                    "com", "pitchcraft", "coach",
                    "TrequoVideoInstrumentation.java")
        self.assertIn("audit-flip.txt", java)
        self.assertIn("AUDIT-FLIP route=", java)
        self.assertIn("AUDIT-TALKBACK route=", java)
        self.assertIn("AppLanguage.DE", java)
        self.assertIn("class InfraFailure", java)
        self.assertIn("killed activity (device/process lost)", java)
        shard = read("scripts", "run-connected-shard.sh")
        self.assertIn("dump_flip_evidence", shard)
        self.assertIn("audit-flip.txt", shard)
        self.assertIn("InfraFailure", shard)
        self.assertNotIn("while", shard)
        sengi = read(".github", "workflows", "trequo-sengi.yml")
        self.assertIn("shard codes: shard0=$c0 shard1=$c1", sengi)
        self.assertIn("Emulator diagnostics", sengi)

    def test_settings_section_frames_publish_and_talkback(self):
        # Train33: Settings index judged 11/20, section pages UNJUDGED
        # (SettingsDetailShotsTest absent from evidenceShotClasses,
        # set-* ungrouped/unranked, cleanShots wiped the frames) and
        # AUDIT-TALKBACK covered only 8 flip-walk route/lang. Pins the
        # whole publish path so the frames cannot silently vanish.
        def read(*parts):
            with open(os.path.join(ROOT, *parts)) as f:
                return f.read()
        gradle = read("android", "app", "build.gradle")
        self.assertIn("'SettingsDetailShotsTest']", gradle)
        sengi = read(".github", "workflows", "trequo-sengi.yml")
        self.assertIn("contact-set-", sengi)
        self.assertIn("set-411-%s.png", sengi)
        self.assertIn("evidence[:48 - len(picks)]", sengi)
        self.assertIn("--min-count 200", sengi)
        gate = read("scripts", "visual_evidence_gate.py")
        self.assertIn('"set-411-about.png"', gate)
        self.assertIn('"set-de411-hub.png"', gate)
        self.assertIn("MIN_TOTAL_PNGS = 200", gate)
        sheet = read("scripts", "render_contact_sheet.py")
        self.assertIn('"set-"', sheet)
        shots = read("android", "app", "src", "test", "java", "com",
                     "pitchcraft", "coach", "SettingsDetailShotsTest.java")
        self.assertIn('run("de411")', shots)
        self.assertIn("settingsSectionSwitchKeepsDockLabelsAndOrder", shots)
        talkback = read("android", "app", "src", "test", "java", "com",
                        "pitchcraft", "coach",
                        "CoachSearchMatchLabTalkBackTest.java")
        self.assertIn("settingsClickablesAreLabelledInGerman", talkback)
        self.assertIn("SETTINGS_SECTIONS", talkback)


    def test_talkback_families_and_board_phase_motion(self):
        # Train34 residue: home/learn/create/profile had no
        # labelled-clickable TalkBack audit (4/11 judged families)
        # and board phase motion had no published sequence frames.
        # Pins both so neither silently vanishes.
        def read(*parts):
            with open(os.path.join(ROOT, *parts)) as f:
                return f.read()
        talkback = read("android", "app", "src", "test", "java", "com",
                        "pitchcraft", "coach",
                        "CoachSearchMatchLabTalkBackTest.java")
        self.assertIn("homeLearnCreateProfileClickablesAreLabelled", talkback)
        self.assertIn(
            "homeLearnCreateProfileClickablesAreLabelledInGerman", talkback)
        motion = read("android", "app", "src", "test", "java", "com",
                      "pitchcraft", "coach", "DockMotionShotsTest.java")
        self.assertIn("boardPhaseSeekSequenceSettles", motion)
        self.assertIn("capture-board-phase-", motion)
        self.assertIn("'DockMotionShotsTest'", read(
            "android", "app", "build.gradle"))
        gate = read("scripts", "visual_evidence_gate.py")
        self.assertIn('"capture-board-phase-0.png"', gate)
        self.assertIn('"capture-board-phase-2.png"', gate)

    def test_talkback_lesson_board_matchsim_run_traversal(self):
        # Train35 residue: lesson/board were the last judged
        # families without a labelled-clickable audit, matchsim
        # run motion had no frames, and TalkBack device tier had
        # no traversal-order evidence. Pins all three.
        def read(*parts):
            with open(os.path.join(ROOT, *parts)) as f:
                return f.read()
        talkback = read("android", "app", "src", "test", "java", "com",
                        "pitchcraft", "coach",
                        "CoachSearchMatchLabTalkBackTest.java")
        self.assertIn("lessonBoardClickablesAreLabelled", talkback)
        self.assertIn("lessonBoardClickablesAreLabelledInGerman", talkback)
        motion = read("android", "app", "src", "test", "java", "com",
                      "pitchcraft", "coach", "DockMotionShotsTest.java")
        self.assertIn("matchSimRunTimelineScrubPosesSettle", motion)
        self.assertIn("capture-matchsim-run-", motion)
        gate = read("scripts", "visual_evidence_gate.py")
        self.assertIn('"capture-matchsim-run-0.png"', gate)
        self.assertIn('"capture-matchsim-run-90.png"', gate)
        connected = read("android", "app", "src", "androidTest", "java",
                         "com", "pitchcraft", "coach",
                         "TrequoVideoInstrumentation.java")
        self.assertIn("talkBackTraversalPrep", connected)
        self.assertIn("AUDIT-TALKBACK-TRAVERSAL", connected)
        self.assertIn("final int total = 13", connected)
        checklist = read("docs", "engineering",
                         "TALKBACK-DEVICE-CHECKLIST.md")
        self.assertIn("AUDIT-TALKBACK-TRAVERSAL", checklist)

    def test_traversal_unlabelled_named_and_coachk_reveal(self):
        # Train36 emulator (a715ac80): traversal unlabelledFocusable
        # 1/3/1/1 counted but unnamed, Coach K reveal had no frames.
        # Pins the naming log, the fake-stream reveal poses and
        # their gate entries so neither silently vanishes.
        def read(*parts):
            with open(os.path.join(ROOT, *parts)) as f:
                return f.read()
        connected = read("android", "app", "src", "androidTest", "java",
                         "com", "pitchcraft", "coach",
                         "TrequoVideoInstrumentation.java")
        self.assertIn('unlabelled=[', connected)
        self.assertIn("getViewIdResourceName", connected)
        self.assertIn("getBoundsInScreen", connected)
        motion = read("android", "app", "src", "test", "java", "com",
                      "pitchcraft", "coach", "DockMotionShotsTest.java")
        self.assertIn("coachKRevealStreamPosesSettle", motion)
        self.assertIn("capture-coachk-reveal-", motion)
        gate = read("scripts", "visual_evidence_gate.py")
        self.assertIn('"capture-coachk-reveal-asking.png"', gate)
        self.assertIn('"capture-coachk-reveal-full.png"', gate)
        checklist = read("docs", "engineering",
                         "TALKBACK-DEVICE-CHECKLIST.md")
        self.assertIn("unlabelled=[", checklist)

    def test_judge_subset_and_render_assertions(self):
        # UI-speed s10: full ~1150-shot artifact upload blocked run97
        # on quota; old picker starved changed families. Pins the
        # judge-subset picker, subset-only artifact, render-assertion
        # harness and TalkBack unlabelled surfacing.
        def read(*parts):
            with open(os.path.join(ROOT, *parts)) as f:
                return f.read()
        sengi = read(".github", "workflows", "trequo-sengi.yml")
        self.assertIn("scripts/judge_subset.py", sengi)
        self.assertIn("trequo-sengi-judge-subset-", sengi)
        self.assertIn("path: /tmp/visual-evidence/**", sengi)
        self.assertNotIn("path: android/app/build/shots/*.png", sengi)
        self.assertIn("unlabelled-nodes.txt", sengi)
        subset = read("scripts", "judge_subset.py")
        self.assertIn("HARD_CEILING = 99", subset)
        harness = read("scripts", "render_assertions.py")
        self.assertIn("gold flood", harness)
        self.assertIn("duplicate bytes", harness)

    def test_sengi_exact_head_publish_unmasked(self):
        # Run101 hole: target_sha=base dispatched on head checked out
        # the base and read SUCCESS; publish exit 2 (judge_subset.py
        # missing on stale checkout) was masked by continue-on-error;
        # artifact quota gave 0 artifacts; MANIFEST stayed stale.
        def read(*parts):
            with open(os.path.join(ROOT, *parts)) as f:
                return f.read()
        sengi = read(".github", "workflows", "trequo-sengi.yml")
        # Expected SHA is always the dispatched head; input cannot
        # redirect the checkout, and every job asserts it first.
        self.assertIn("TREQUO_EXPECTED_SHA: ${{ github.sha }}", sengi)
        self.assertNotIn("inputs.target_sha || github.sha", sengi)
        self.assertEqual(
            sengi.count("Assert target_sha is exact dispatched head"), 3)
        self.assertIn("stale/base SHA proof refused", sengi)
        # Publish step: no masking, MANIFEST verified before push.
        pub = sengi.index("Publish capped visual evidence")
        nxt = sengi.index("actions/upload-artifact", pub)
        self.assertNotIn("continue-on-error: true", sengi[pub:nxt])
        self.assertIn(
            'grep -qx "candidate_sha=$TREQUO_EXPECTED_SHA"', sengi)
        self.assertIn("test -f scripts/judge_subset.py", sengi)
        # Judge-subset artifact: only after publish success, unmasked,
        # error on no files (never 0-artifact green), quota-safe size
        # verified in publish (<100 files, <=12MiB).
        art = sengi.index("trequo-sengi-judge-subset-")
        block = sengi[sengi.rindex("actions/upload-artifact", 0, art):art + 400]
        self.assertNotIn("continue-on-error: true", block)
        self.assertIn("if-no-files-found: error", sengi)
        self.assertIn(
            "if: steps.publish-evidence.outcome == 'success'", sengi)
        self.assertIn('test "$files" -lt 100', sengi)
        self.assertIn('test "$bytes" -le 12582912', sengi)
        subset = read("scripts", "judge_subset.py")
        self.assertIn("default=10 * 1024 * 1024", subset)
        self.assertIn("starved by byte cap", subset)

    def test_visible_motion_capture_gate(self):
        # 2026-12-31: Sengi zeroes animation scales, so motion was
        # invisible/unjudged. Check14 restores scale 1 in-check,
        # frame-diff asserts, restores 0; CI re-asserts pulled PNGs.
        def read(*parts):
            with open(os.path.join(ROOT, *parts)) as f:
                return f.read()
        connected = read("android", "app", "src", "androidTest", "java",
                         "com", "pitchcraft", "coach",
                         "TrequoVideoInstrumentation.java")
        self.assertIn("motionCaptureSequence", connected)
        self.assertIn("final int total = 14;", connected)
        self.assertIn("AUDIT-MOTION", connected)
        for seq in ("exhibit-reveal", "board-step", "session-phase",
                    "dock-shrink", "reduced-exhibit"):
            self.assertIn(seq, connected)
        gate = read("scripts", "motion_frame_diff.py")
        self.assertIn("MIN_MID_DIFF", gate)
        self.assertIn("MAX_REDUCED_DIFF", gate)
        sengi = read(".github", "workflows", "trequo-sengi.yml")
        self.assertIn("scripts/motion_frame_diff.py", sengi)
        self.assertIn("AUDIT-MOTION", sengi)


if __name__ == "__main__":
    unittest.main()
