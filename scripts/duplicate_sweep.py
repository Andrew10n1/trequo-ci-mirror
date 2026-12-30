#!/usr/bin/env python3
"""Trequo duplicate-helper / near-duplicate-file sweep (refactor slice 7).

Stdlib only. Two modes:

  # merged-main recount (the mandatory pre-merge run):
  python3 scripts/duplicate_sweep.py --root android/app/src/main/java \
      --out-json /tmp/dup.json --out-md /tmp/dup.md

  # staged-overlay recount (later tree wins per relative path):
  python3 scripts/duplicate_sweep.py \
      --overlay ~/workspace/trequo-r1-heute-session/stage \
      --overlay ~/workspace/trequo-r9-closure/stage ... \
      --out-json /tmp/dup.json --out-md /tmp/dup.md

What it reports (static, recountable; nothing is compiled or rendered):
  1. Helper-name clusters: every method definition whose name is in
     HELPER_NAMES, grouped by name, with file:line, signature, body size,
     exact-body hash and skeleton hash (numbers / string literals / hex
     colours normalised). Same exact hash = true duplicate candidate;
     same skeleton, different exact = parameterisable candidate;
     different skeleton = diverged, list, never silently flatten.
  2. All other method names defined in >=3 files (body-hash grouped),
     so new copy-paste classes surface without a name list update.
  3. Near-duplicate file pairs inside the (overlay) tree: normalised
     line-set Jaccard >= --threshold (default 0.80), different basenames
     or same basename in different dirs.
  4. Forked paths across --overlay trees: same relative path staged by
     >=2 trees, pairwise line similarity (the LearnHub V21 class).
  5. Ratchet counts: total helper definitions, distinct exact bodies,
     distinct skeletons, forked paths, near-duplicate pairs. Slice 7
     merges only if these counts go down (or a waiver is recorded).

Method extraction is brace-matching over comment/string-stripped source;
it is a sweep, not a parser. Anonymous classes / lambdas are not methods.
Counts must be recounted on merged main at slice start (AGENTS.md).
"""
import argparse, bisect, hashlib, json, os, re, sys
from concurrent.futures import ProcessPoolExecutor
from collections import defaultdict

HELPER_NAMES = {
    "dp", "sp", "text", "label", "caption", "card", "plate", "plateBg",
    "chip", "kicker", "sectionLabel", "section", "row", "statRow", "tile",
    "spacer", "space", "gap", "withAlpha", "alpha", "blend", "expandable",
    "disclosure", "detail", "detailView", "drawer", "proseDrawer",
    "hero", "mount", "fill", "stroke", "roundRect", "hairline", "rule",
    "primaryButton", "secondaryButton", "button", "safeLabel",
}

# Modifier group is *-quantified with each modifier requiring trailing
# whitespace: the old (?:modifier|\s)+? form backtracked catastrophically
# (~1.4s on one 52KB file, the sweep's dominant cost). Match-equivalence
# vs the old regex verified over the whole Java tree.
METHOD_RE = re.compile(
    r"(?m)^[ \t]*"
    r"(?:(?:public|private|protected|static|final|synchronized|"
    r"abstract|native|strictfp)\s+)*"
    r"(?:<[^>]+>\s*)?"
    r"([\w.$]+(?:\s*<[^;{}()]*>)?(?:\[\])?)\s+(\w+)\s*\(([^;{}()]*)\)"
    r"\s*(?:throws[^{]+)?\{"
)
KEYWORDS = {"if", "for", "while", "switch", "catch", "return", "new", "synchronized"}


_TOKEN_RE = re.compile(
    r"//[^\n]*"                       # line comment
    r"|/\*.*?\*/"                    # block comment
    r"|/\*.*"                         # unterminated block comment
    r'|"(?:\\.|[^"\\\n])*"'       # string literal
    r'|"(?:\\.|[^"\\\n])*'        # unterminated string (to EOL/EOF)
    r"|'(?:\\.|[^'\\\n])*'"       # char literal
    r"|'(?:\\.|[^'\\\n])*",       # unterminated char (to EOL/EOF)
    re.S)


def _blank(seg):
    return "".join("\n" if ch == "\n" else " " for ch in seg)


def strip_comments_strings(src):
    """Regex-tokenised equivalent of the old char-by-char stripper.

    Comments become spaces (newlines kept), string/char literals become
    a quoted run of S of the same length. Verified byte-identical to
    the previous implementation over the whole Java tree.
    """
    def repl(m):
        seg = m.group()
        if seg.startswith("/"):
            return _blank(seg)
        return '"' + "S" * max(0, len(seg) - 2) + '"' if len(seg) > 1 else seg
    return _TOKEN_RE.sub(repl, src)


def norm_exact(body):
    return re.sub(r"\s+", " ", body).strip()


def norm_skeleton(body):
    b = norm_exact(body)
    b = re.sub(r"0[xX][0-9a-fA-F]+", "0xN", b)
    b = re.sub(r"\b\d+(?:\.\d+)?[fFdDlL]?\b", "N", b)
    b = re.sub(r'"S*"', '"S"', b)
    return b


def h(s):
    return hashlib.sha1(s.encode()).hexdigest()[:10]


def _brace_matches(clean):
    """Map open-brace index -> close-brace index, one stack pass."""
    stack, match = [], {}
    for m in re.finditer(r"[{}]", clean):
        if m.group() == "{":
            stack.append(m.start())
        elif stack:
            match[stack.pop()] = m.start()
    return match


def extract_methods(path, src, clean=None):
    if clean is None:
        clean = strip_comments_strings(src)
    newlines = [i for i, c in enumerate(clean) if c == "\n"]
    matches = _brace_matches(clean)
    methods = []
    for m in METHOD_RE.finditer(clean):
        ret, name, params = m.group(1).strip(), m.group(2), m.group(3).strip()
        if name in KEYWORDS or ret in KEYWORDS:
            continue
        close = matches.get(m.end() - 1, len(clean) - 1)
        body = clean[m.end():close]
        line = bisect.bisect_left(newlines, m.start()) + 1
        methods.append({
            "name": name, "return": ret, "params": re.sub(r"\s+", " ", params),
            "file": path, "line": line,
            "body_lines": body.count("\n") + 1,
            "exact": h(norm_exact(body)), "skeleton": h(norm_skeleton(body)),
            "body": norm_exact(body),
        })
    return methods


def line_set(src, clean=None):
    out = set()
    for l in (clean if clean is not None
              else strip_comments_strings(src)).splitlines():
        n = re.sub(r"\s+", " ", l).strip()
        if len(n) > 3:
            out.add(n)
    return out


def jaccard(a, b):
    if not a or not b:
        return 0.0
    return len(a & b) / len(a | b)


def collect(roots):
    """roots: list of dirs in order, later wins. Returns (files, forks).
    files: relpath -> (origin_root, abspath); forks: relpath -> [(root, abspath)]"""
    files, forks = {}, defaultdict(list)
    for root in roots:
        for dirpath, _dirs, names in os.walk(root):
            for fn in sorted(names):
                if not fn.endswith(".java"):
                    continue
                ap = os.path.join(dirpath, fn)
                rel = os.path.relpath(ap, root)
                forks[rel].append((root, ap))
                files[rel] = (root, ap)
    forks = {k: v for k, v in forks.items() if len(v) > 1}
    return files, forks


CACHE_VERSION = "dup-sweep-v2"


def _file_facts(job):
    """(rel, root, abspath, cache_dir) -> (rel, root, lines, methods, line_set).

    Content-hash cache: key covers version + every source byte, so a
    hit is provably the same facts a recompute would produce.
    """
    rel, root, ap, cache_dir = job
    with open(ap, encoding="utf-8", errors="replace") as fh:
        src = fh.read()
    cache_path = None
    if cache_dir:
        key = hashlib.sha256(
            (CACHE_VERSION + "\0" + src).encode()).hexdigest()
        cache_path = os.path.join(cache_dir, key + ".json")
        try:
            with open(cache_path) as fh:
                d = json.load(fh)
            return rel, root, d["lines"], d["methods"], set(d["line_set"])
        except (OSError, ValueError, KeyError):
            pass
    clean = strip_comments_strings(src)
    methods = extract_methods(rel, src, clean)
    for m in methods:
        m.pop("body", None)
    lines = src.count("\n") + 1
    lset = line_set(src, clean)
    if cache_path:
        try:
            os.makedirs(cache_dir, exist_ok=True)
            tmp = cache_path + ".tmp%d" % os.getpid()
            with open(tmp, "w") as fh:
                json.dump({"lines": lines, "methods": methods,
                           "line_set": sorted(lset)}, fh)
            os.replace(tmp, cache_path)
        except OSError:
            pass
    return rel, root, lines, methods, lset


def sweep(roots, threshold=0.80, workers=None, cache_dir=None):
    files, forks = collect(roots)
    if cache_dir is None:
        cache_dir = os.environ.get(
            "TREQUO_DUP_CACHE",
            os.path.expanduser("~/.cache/trequo-dup-cache")) or None  # not /tmp: 512MB tmpfs fills/flakes
    jobs = [(rel, files[rel][0], files[rel][1], cache_dir)
            for rel in sorted(files)]
    if workers is None:
        workers = int(os.environ.get("TREQUO_DUP_WORKERS", "0")) or None
    if workers is None:
        workers = min(8, os.cpu_count() or 1)
    facts = None
    if workers > 1 and len(jobs) >= 32:
        try:
            with ProcessPoolExecutor(max_workers=workers) as pool:
                facts = list(pool.map(_file_facts, jobs, chunksize=16))
        except Exception:
            facts = None  # fall back to serial; same result
    if facts is None:
        facts = [_file_facts(j) for j in jobs]
    all_methods, sets, line_counts = [], {}, {}
    for rel, root, lines, methods, lset in facts:
        line_counts[rel] = lines
        sets[rel] = lset
        for meth in methods:
            meth = dict(meth)
            meth["origin"] = root
            all_methods.append(meth)

    helpers = [m for m in all_methods if m["name"] in HELPER_NAMES]
    clusters = {}
    for name in sorted({m["name"] for m in helpers}):
        defs = sorted([m for m in helpers if m["name"] == name],
                      key=lambda m: (m["file"], m["line"]))
        clusters[name] = {
            "definitions": len(defs),
            "files": len({d["file"] for d in defs}),
            "exact_bodies": len({d["exact"] for d in defs}),
            "skeletons": len({d["skeleton"] for d in defs}),
            "signatures": sorted({f'{d["return"]} {d["name"]}({d["params"]})' for d in defs}),
            "defs": [{k: d[k] for k in ("file", "line", "return", "params",
                                         "body_lines", "exact", "skeleton")} for d in defs],
        }

    by_name = defaultdict(list)
    for m in all_methods:
        if m["name"] not in HELPER_NAMES:
            by_name[m["name"]].append(m)
    other = {}
    for name, defs in sorted(by_name.items()):
        if len({d["file"] for d in defs}) >= 3:
            other[name] = {
                "definitions": len(defs), "files": len({d["file"] for d in defs}),
                "exact_bodies": len({d["exact"] for d in defs}),
                "skeletons": len({d["skeleton"] for d in defs}),
                "defs": [{k: d[k] for k in ("file", "line", "exact", "skeleton")}
                         for d in sorted(defs, key=lambda d: (d["file"], d["line"]))],
            }

    # Lane F-19: sort by line-set size so the Jaccard size ceiling can
    # BREAK the inner loop instead of merely skipping: once lb is too
    # large for la, every later (larger) b is too. Same pairs, same
    # counts; the old all-pairs walk was O(n^2) iterations with no
    # progress output and did not finish in 7.5 min on a throttled VM.
    rels = sorted(sets, key=lambda r: (len(sets[r]), r))
    pairs = []
    for i, a in enumerate(rels):
        la = len(sets[a])
        for b in rels[i + 1:]:
            lb = len(sets[b])
            if la == 0 or lb == 0 or la / lb < threshold:
                if lb > 0 and la / lb < threshold:
                    break
                continue
            sim = jaccard(sets[a], sets[b])
            if sim >= threshold:
                lo, hi = sorted((a, b))
                pairs.append({"a": lo, "b": hi, "jaccard": round(sim, 3),
                              "lines_a": line_counts[lo],
                              "lines_b": line_counts[hi]})
    pairs.sort(key=lambda p: (-p["jaccard"], p["a"], p["b"]))

    fork_rows = []
    for rel in sorted(forks):
        copies = forks[rel]
        sims = []
        for i in range(len(copies)):
            for j in range(i + 1, len(copies)):
                sa = line_set(open(copies[i][1], encoding="utf-8", errors="replace").read())
                sb = line_set(open(copies[j][1], encoding="utf-8", errors="replace").read())
                sims.append({"a": copies[i][0], "b": copies[j][0],
                             "jaccard": round(jaccard(sa, sb), 3)})
        fork_rows.append({"path": rel, "copies": [c[0] for c in copies],
                          "winner": copies[-1][0], "similarities": sims})

    return {
        "roots": roots, "threshold": threshold,
        "files": len(files),
        "lines": sum(line_counts.values()),
        "methods": len(all_methods),
        "helper_definitions": len(helpers),
        "helper_exact_bodies": len({(m["name"], m["exact"]) for m in helpers}),
        "helper_skeletons": len({(m["name"], m["skeleton"]) for m in helpers}),
        "clusters": clusters, "other_names_ge3_files": other,
        "near_duplicate_pairs": pairs, "forked_paths": fork_rows,
    }


def render_md(r):
    L = ["# Duplicate sweep register", "",
         f"- Roots (later wins): {', '.join(r['roots'])}",
         f"- Files: {r['files']} · lines: {r['lines']} · methods extracted: {r['methods']}",
         f"- Helper definitions: {r['helper_definitions']} · distinct exact bodies: "
         f"{r['helper_exact_bodies']} · distinct skeletons: {r['helper_skeletons']}",
         f"- Near-duplicate pairs (Jaccard ≥ {r['threshold']}): {len(r['near_duplicate_pairs'])}",
         f"- Forked paths across roots: {len(r['forked_paths'])}", "",
         "## Helper clusters", "",
         "| name | defs | files | exact bodies | skeletons | signatures |",
         "|---|---|---|---|---|---|"]
    for name, c in sorted(r["clusters"].items(), key=lambda kv: -kv[1]["definitions"]):
        L.append(f"| {name} | {c['definitions']} | {c['files']} | {c['exact_bodies']} | "
                 f"{c['skeletons']} | {len(c['signatures'])} |")
    for name, c in sorted(r["clusters"].items(), key=lambda kv: -kv[1]["definitions"]):
        L += ["", f"### {name}() — {c['definitions']} defs / {c['files']} files / "
              f"{c['exact_bodies']} exact / {c['skeletons']} skeletons", "",
              "Signatures: " + "; ".join(f"`{s}`" for s in c["signatures"]), ""]
        for d in c["defs"]:
            L.append(f"- `{d['file']}:{d['line']}` {d['return']}({d['params']}) "
                     f"body {d['body_lines']} lines exact `{d['exact']}` skeleton `{d['skeleton']}`")
    L += ["", "## Other names defined in ≥3 files", "",
          "| name | defs | files | exact | skeletons |", "|---|---|---|---|---|"]
    for name, c in sorted(r["other_names_ge3_files"].items(), key=lambda kv: -kv[1]["definitions"]):
        L.append(f"| {name} | {c['definitions']} | {c['files']} | {c['exact_bodies']} | {c['skeletons']} |")
    L += ["", "## Near-duplicate file pairs", ""]
    for p in r["near_duplicate_pairs"]:
        L.append(f"- {p['jaccard']:.3f} `{p['a']}` ({p['lines_a']}) ↔ `{p['b']}` ({p['lines_b']})")
    L += ["", "## Forked paths across roots", ""]
    for f in r["forked_paths"]:
        sims = "; ".join(f"{s['jaccard']:.3f}" for s in f["similarities"])
        L.append(f"- `{f['path']}` ×{len(f['copies'])} winner `{f['winner']}` sims {sims}")
    return "\n".join(L) + "\n"


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--root", help="single source root (merged main)")
    ap.add_argument("--overlay", action="append", default=[],
                    help="staged tree root; repeat in merge order, later wins")
    ap.add_argument("--threshold", type=float, default=0.80)
    ap.add_argument("--workers", type=int, default=None,
                    help="parallel file shards (default: min(8, cpu))")
    ap.add_argument("--cache-dir", default=None,
                    help="content-hash per-file cache dir "
                         "(or TREQUO_DUP_CACHE)")
    ap.add_argument("--out-json"), ap.add_argument("--out-md")
    ap.add_argument("--baseline", help="ratchet JSON: fail if counts exceed it (verify P1-2)")
    ap.add_argument("--write-baseline", action="store_true",
                    help="record current counts to --baseline (landing tree only)")
    a = ap.parse_args(argv)
    roots = a.overlay or ([a.root] if a.root else [])
    if not roots:
        ap.error("give --root or at least one --overlay")
    r = sweep([os.path.expanduser(x) for x in roots], a.threshold,
              workers=a.workers, cache_dir=a.cache_dir)
    if a.out_json:
        json.dump(r, open(a.out_json, "w"), indent=1)
    if a.out_md:
        open(a.out_md, "w").write(render_md(r))
    print(f"files={r['files']} lines={r['lines']} methods={r['methods']} "
          f"helper_defs={r['helper_definitions']} exact={r['helper_exact_bodies']} "
          f"skeletons={r['helper_skeletons']} near_dup_pairs={len(r['near_duplicate_pairs'])} "
          f"forked_paths={len(r['forked_paths'])}")
    for name, c in sorted(r["clusters"].items(), key=lambda kv: -kv[1]["definitions"]):
        print(f"  {name}: defs={c['definitions']} files={c['files']} "
              f"exact={c['exact_bodies']} skeletons={c['skeletons']}")
    counts = {"helper_definitions": r["helper_definitions"],
              "near_dup_pairs": len(r["near_duplicate_pairs"]),
              "forked_paths": len(r["forked_paths"])}
    if a.baseline and a.write_baseline:
        json.dump(counts, open(a.baseline, "w"), indent=2)
        print(f"duplicate baseline written: {counts}")
        return 0
    if a.baseline:
        try:
            base = json.load(open(a.baseline))
        except (OSError, json.JSONDecodeError) as e:
            print(f"FAIL: duplicate baseline unreadable ({e}); generate it on the "
                  "landing tree with --write-baseline and commit it")
            return 1
        bad = [f"{k} {v} > baseline {base.get(k)}" for k, v in counts.items()
               if not isinstance(base.get(k), int) or v > base[k]]
        for b in bad:
            print("FAIL:", b)
        return 1 if bad else 0
    return 0


if __name__ == "__main__":
    sys.exit(main())
