# Advanced proof wiring (train72+ proof/redfix only)

Owner 2026-12-31: no partial, Andrew is not the tester. These files are the
advanced proof layer; dependency-adding wiring rides the proof slot so no
train breaks compile on an unproven dependency.

- Maestro: `maestro test tools/maestro/chain-notes-gamelab.yaml` and
  `clickable-census.yaml` on emulator/free device (CLI free, cloud paid).
- Roborazzi screenshot/accessibility: add
  `io.github.takahirom.roborazzi:roborazzi:1.32.0` + compose-less
  `captureRoboImage` in the unit job beside existing shotsTest; baselines
  reviewed, never auto-accepted.
- ATF AccessibilityChecks: add
  `com.google.android.apps.common.testing.accessibility.framework:accessibility-test-framework:4.1.1`
  androidTestImplementation; run checks per route, denominator 59/59,
  gate via `scripts/advanced_proof_gate.py talkback <traversal-log>`.
- Macrobenchmark/Baseline/Perfetto: see tools/benchmark/StartupBenchmark.kt.txt;
  gate via `advanced_proof_gate.py perf-anr <logcat-or-trace-text>`.
- APK identity: `advanced_proof_gate.py apk-identity <apk>` prints
  package/size/sha256; integrator transcribes before any install claim.
- Jazzer import fuzz: see tools/fuzz/ImportFuzzTarget.java; runnable now via
  `advanced_proof_gate.py fuzz-import` (2000 deterministic mutations).
- Clickable census: `advanced_proof_gate.py clickable-census audit-routes.txt`
  requires 59/59 routes and unlabelledClickable sum 0.
