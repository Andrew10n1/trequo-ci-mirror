#!/usr/bin/env python3
"""Trequo performance / ANR gate (P2 proof, 2026-12-31).

Red = fail. No waivers, no soft-fail: any threshold breach, any fatal
exception, any ANR in the logcat window, or missing evidence exits 1.

Thresholds (emulator tier, swiftshader; device tier is stricter and
separate -- a green emulator gate never claims device perf):
  cold startup   median TotalTime <= 3000 ms, worst <= 5000 ms (5 runs)
  scroll jank    janky frames <= 20% of rendered, p95 <= 48 ms,
                 p99 <= 100 ms (dumpsys gfxinfo summary)
  crash / ANR    0 FATAL EXCEPTION, 0 ANR, 0 process-death of the app
                 package in the logcat captured across the 59-route walk

Modes:
  file mode (unit-testable, CI artifact re-check):
    perf_gate.py --startup startup.txt --gfxinfo gfxinfo.txt \
                 --logcat logcat.txt --package com.pitchcraft.coach
  adb mode (mirror GHA emulator job / Sengi shell step, free routes):
    perf_gate.py --adb --package com.pitchcraft.coach \
                 --activity com.pitchcraft.coach/.MainActivity \
                 --logcat logcat.txt
    Cold-starts the activity 5x (am force-stop + am start -W), resets
    gfxinfo, swipes the home scroll surface 10x, dumps gfxinfo, then
    evaluates all three evidence streams. The 59-route walk itself is
    TrequoVideoInstrumentation check 9; run this gate in the same job
    with logcat captured across that walk (--logcat), so crash/ANR
    scanning covers all 59 routes, not only startup+scroll.
"""
import argparse
import re
import statistics
import subprocess
import sys

STARTUP_MEDIAN_MS = 3000
STARTUP_WORST_MS = 5000
STARTUP_RUNS = 5
JANKY_PCT_MAX = 20.0
P95_MS_MAX = 48
P99_MS_MAX = 100

FATAL_PATTERNS = [
    re.compile(r"FATAL EXCEPTION"),
    re.compile(r"ANR in \S+"),
    re.compile(r"Input dispatching timed out"),
    re.compile(r"Process \S+ \(pid \d+\) has died"),
]


def parse_startup(text):
    """TotalTime values (ms) from `am start -W` output blocks."""
    return [int(m) for m in re.findall(r"TotalTime:\s*(\d+)", text)]


def parse_gfxinfo(text):
    """Summary dict from `dumpsys gfxinfo <pkg>` or None fields."""
    def grab(pattern, cast=float):
        m = re.search(pattern, text)
        return cast(m.group(1)) if m else None
    return {
        "total_frames": grab(r"Total frames rendered:\s*(\d+)", int),
        "janky_pct": grab(r"Janky frames:\s*\d+\s*\(([\d.]+)%\)"),
        "p50": grab(r"50th percentile:\s*(\d+)ms", int),
        "p90": grab(r"90th percentile:\s*(\d+)ms", int),
        "p95": grab(r"95th percentile:\s*(\d+)ms", int),
        "p99": grab(r"99th percentile:\s*(\d+)ms", int),
    }


def scan_logcat(text, package):
    """Crash/ANR lines for the app package. Returns list of hits."""
    hits = []
    for line in text.splitlines():
        if package and package not in line and "FATAL EXCEPTION" not in line:
            # ANR/process-death lines name the package; a bare FATAL
            # header is followed by a Process: line, checked below.
            if "ANR in" in line or "has died" in line:
                continue
        for pat in FATAL_PATTERNS:
            if pat.search(line):
                if "has died" in line and package and package not in line:
                    continue
                if "ANR in" in line and package and package not in line:
                    continue
                hits.append(line.strip())
                break
    # A FATAL EXCEPTION whose Process: line is another package is not
    # ours; drop it only when the following Process line proves that.
    lines = text.splitlines()
    for i, line in enumerate(lines):
        if "FATAL EXCEPTION" in line and package:
            window = "\n".join(lines[i:i + 4])
            m = re.search(r"Process:\s*(\S+),", window)
            if m and m.group(1) != package and line.strip() in hits:
                hits.remove(line.strip())
    return hits


def evaluate(startup_ms, gfx, logcat_text, package):
    """Returns (ok, report_lines). Missing evidence is a failure."""
    lines = []
    ok = True

    if len(startup_ms) < STARTUP_RUNS:
        ok = False
        lines.append(
            f"PERF startup FAIL evidence {len(startup_ms)}/{STARTUP_RUNS} runs")
    else:
        med = statistics.median(startup_ms)
        worst = max(startup_ms)
        good = med <= STARTUP_MEDIAN_MS and worst <= STARTUP_WORST_MS
        ok = ok and good
        lines.append(
            f"PERF startup {'PASS' if good else 'FAIL'} runs={startup_ms} "
            f"median={med:.0f}ms<={STARTUP_MEDIAN_MS} "
            f"worst={worst}ms<={STARTUP_WORST_MS}")

    if not gfx or gfx.get("total_frames") in (None, 0) \
            or gfx.get("janky_pct") is None or gfx.get("p95") is None \
            or gfx.get("p99") is None:
        ok = False
        lines.append(f"PERF scroll FAIL evidence missing gfx={gfx}")
    else:
        good = (gfx["janky_pct"] <= JANKY_PCT_MAX
                and gfx["p95"] <= P95_MS_MAX and gfx["p99"] <= P99_MS_MAX)
        ok = ok and good
        lines.append(
            f"PERF scroll {'PASS' if good else 'FAIL'} "
            f"frames={gfx['total_frames']} janky={gfx['janky_pct']}%"
            f"<={JANKY_PCT_MAX} p50={gfx['p50']}ms p90={gfx['p90']}ms "
            f"p95={gfx['p95']}ms<={P95_MS_MAX} p99={gfx['p99']}ms<={P99_MS_MAX}")

    if logcat_text is None:
        ok = False
        lines.append("PERF crash-anr FAIL evidence missing logcat")
    else:
        hits = scan_logcat(logcat_text, package)
        good = not hits
        ok = ok and good
        lines.append(
            f"PERF crash-anr {'PASS' if good else 'FAIL'} "
            f"fatal/anr hits={len(hits)} (59-route walk window)")
        for hit in hits[:10]:
            lines.append(f"PERF crash-anr HIT {hit}")

    lines.append(f"PERF GATE {'PASS' if ok else 'FAIL'}")
    return ok, lines


def adb(*args, timeout=120):
    return subprocess.run(["adb", *args], capture_output=True,
                          text=True, timeout=timeout).stdout


def run_adb(package, activity):
    startup = []
    for _ in range(STARTUP_RUNS):
        adb("shell", "am", "force-stop", package)
        out = adb("shell", "am", "start", "-W", "-n", activity)
        startup.extend(parse_startup(out))
    adb("shell", "dumpsys", "gfxinfo", package, "reset")
    # Scroll the home surface: 10 upward swipes, centre column.
    size = adb("shell", "wm", "size")
    m = re.search(r"(\d+)x(\d+)", size)
    w, h = (int(m.group(1)), int(m.group(2))) if m else (1080, 2400)
    for _ in range(10):
        adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.8)),
            str(w // 2), str(int(h * 0.3)), "300")
    gfx = parse_gfxinfo(adb("shell", "dumpsys", "gfxinfo", package))
    return startup, gfx


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--package", default="com.pitchcraft.coach")
    ap.add_argument("--activity",
                    default="com.pitchcraft.coach/.MainActivity")
    ap.add_argument("--startup", help="file with am start -W output")
    ap.add_argument("--gfxinfo", help="file with dumpsys gfxinfo output")
    ap.add_argument("--logcat", help="logcat captured across route walk")
    ap.add_argument("--adb", action="store_true",
                    help="collect startup+scroll evidence via adb")
    args = ap.parse_args(argv)

    if args.adb:
        startup, gfx = run_adb(args.package, args.activity)
    else:
        startup = parse_startup(open(args.startup).read()) \
            if args.startup else []
        gfx = parse_gfxinfo(open(args.gfxinfo).read()) \
            if args.gfxinfo else None
    logcat = open(args.logcat, errors="replace").read() \
        if args.logcat else None

    ok, lines = evaluate(startup, gfx, logcat, args.package)
    print("\n".join(lines))
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
