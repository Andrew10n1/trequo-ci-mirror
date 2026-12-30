#!/usr/bin/env python3
"""Wire-all W6 denominator gate (2026-12-24). Fail-closed, source tier.

Denominators, all printed, any miss exits 1 (no skip, no warn-only):
 1. Exporter whitelist: every row in content/export-whitelist.json exists,
    parses (JSON rows), carries its required top-level keys; every declared
    standalone Android asset exists and parses; every top-level asset
    *.json / asset dir on disk is registered (entry asset, baseAssets or
    baseAssetDirs) -- an unregistered new asset fails.
 2. Routes: RouteRegistry rows vs MainActivity.showPage cases vs literal
    showPage/showPageBack targets in main Java. Unknown target, registered
    route with no dispatch case (analyse/growth are rewritten before
    dispatch and must keep that rewrite), case with no registry row,
    parent chain not terminating at home (null parent only for home),
    duplicate key: all fail. Reachable = targeted literally, or alias of a
    targeted canonical, or home (launcher/root). Unreachable canonical
    routes fail by name.
 3. Manifest components: every AndroidManifest component class file exists
    and is referenced outside its own file or is a system entry
    (launcher/widget/receiver/provider named in SYSTEM_ENTRY).
 4. String parity: <string>/<plurals>/<string-array> names in strings*.xml
    identical across values / values-en / values-de.
 5. Suites: every jsSuites file in the whitelist exists (CI also runs them
    by name); every javaSuites class exists under src/test with an @Test
    (Gradle testDebugUnitTest discovery denominator).
Secret scanning stays in scripts/security_scan.py (lane4, redacted: it
prints file/line/rule only, never values); CI runs it fail-closed.
Usage: python3 scripts/check_wireall_gates.py [repo-root]
"""
import glob
import json
import os
import re
import sys
import xml.etree.ElementTree as ET

SYSTEM_ENTRY = {"MainActivity", "TrequoWidget", "ReminderActionReceiver",
                "ExportProvider"}
REWRITTEN = {"analyse": "study", "growth": "profile"}


def fail_list(title, items, failures):
    print(f"{title}: {len(items)}")
    for item in items:
        print(f"  FAIL {item}")
    failures.extend(items)


def main(root):
    failures = []
    reg_path = os.path.join(root, "content/export-whitelist.json")
    if not os.path.isfile(reg_path):
        print("FAIL content/export-whitelist.json missing")
        return 1
    reg = json.load(open(reg_path, encoding="utf-8"))
    entries = reg["entries"]
    ids = [e["id"] for e in entries]
    if len(ids) != len(set(ids)):
        failures.append("duplicate whitelist id")
    # 1. whitelist rows + assets denominator
    bad = []
    for e in entries:
        for rel in [e["content"]] + ([e["asset"]] if e.get("asset") else []):
            p = os.path.join(root, rel)
            if not os.path.isfile(p):
                bad.append(f"{e['id']}: missing {rel}")
                continue
            if rel.endswith(".json"):
                try:
                    data = json.load(open(p, encoding="utf-8"))
                except Exception as exc:  # parse error only, no content echoed
                    bad.append(f"{e['id']}: unparseable {rel} ({type(exc).__name__})")
                    continue
                if rel == e["content"]:
                    for key in e.get("requiredKeys", []):
                        if not isinstance(data, dict) or key not in data:
                            bad.append(f"{e['id']}: {rel} missing key {key}")
    assets_dir = os.path.join(root, "android/app/src/main/assets")
    registered = {os.path.basename(e["asset"]) for e in entries if e.get("asset")}
    # gradle-single-source rows (integration 2026-12-24): asset is produced
    # at build time from content/; verify build.gradle copies it and no
    # committed duplicate sits in assets/ (C-20).
    gradle_path = os.path.join(root, "android/app/build.gradle")
    gradle = open(gradle_path, encoding="utf-8").read() if os.path.isfile(gradle_path) else ""
    for e in entries:
        if e.get("disposition") == "gradle-single-source":
            name = e.get("assetName", "")
            if name not in gradle:
                bad.append(f"{e['id']}: assetName {name} not in build.gradle single-source list")
            if os.path.isfile(os.path.join(root, "android/app/src/main/assets", name)):
                bad.append(f"{e['id']}: committed duplicate asset {name} (single-source it)")
    registered |= set(reg.get("baseAssets", []))
    on_disk = {n for n in os.listdir(assets_dir)
               if os.path.isfile(os.path.join(assets_dir, n))}
    dirs_on_disk = {n for n in os.listdir(assets_dir)
                    if os.path.isdir(os.path.join(assets_dir, n))}
    unregistered = sorted(on_disk - registered)
    unregistered_dirs = sorted(dirs_on_disk - set(reg.get("baseAssetDirs", []))
                               - {"translations"})
    stale = sorted(registered - on_disk)
    print(f"whitelist entries: {len(entries)} "
          f"({sum(1 for e in entries if e.get('asset'))} standalone-asset, "
          f"{sum(1 for e in entries if not e.get('asset'))} no-asset)")
    for e in entries:
        if not e.get("asset"):
            print(f"  no-asset [{e['disposition']}] {e['id']} {e['content']}")
    print(f"assets on disk: {len(on_disk)} files, {len(dirs_on_disk)} dirs; "
          f"registered names: {len(registered)}")
    fail_list("whitelist row failures", bad, failures)
    fail_list("unregistered asset files", unregistered, failures)
    fail_list("unregistered asset dirs", unregistered_dirs, failures)
    fail_list("registered assets missing on disk", stale, failures)

    # 2. routes denominator
    rr = open(os.path.join(
        root, "android/app/src/main/java/com/pitchcraft/coach/"
              "RouteRegistry.java"), encoding="utf-8").read()
    rows = re.findall(r'add\("([^"]+)",\s*"([^"]+)",\s*(null|"([^"]*)")', rr)
    keys = [r[0] for r in rows]
    canon = {r[0]: r[1] for r in rows}
    parent = {r[0]: (r[3] if r[2] != "null" else None) for r in rows}
    ma = open(os.path.join(
        root, "android/app/src/main/java/com/pitchcraft/coach/"
              "MainActivity.java"), encoding="utf-8").read()
    seg = ma[ma.index("void showPage(String next)"):]
    cases = set(re.findall(r'case "([^"]+)":', seg[:seg.index("default:")]))
    targets = set()
    java_files = glob.glob(os.path.join(
        root, "android/app/src/main/java/**/*.java"), recursive=True)
    corpus = {}
    for f in java_files:
        corpus[f] = open(f, encoding="utf-8", errors="ignore").read()
        targets |= set(re.findall(r'showPage(?:Back)?\("([^"]+)"\)', corpus[f]))
    print(f"routes registered: {len(keys)} "
          f"(canonical {len(set(canon.values()))}, "
          f"aliases {sorted(k for k in keys if canon[k] != k)})")
    print(f"showPage cases: {len(cases)}; literal nav targets: {len(targets)}")
    route_bad = []
    if len(keys) != len(set(keys)):
        route_bad.append("duplicate route key")
    route_bad += [f"unknown nav target {t}" for t in sorted(targets - set(keys))]
    route_bad += [f"case without registry row {c}"
                  for c in sorted(cases - set(keys))]
    for src, dst in REWRITTEN.items():
        if f'"{src}".equals(next)) next = "{dst}"' not in ma:
            route_bad.append(f"alias rewrite {src}->{dst} missing in showPage")
    route_bad += [f"registered route without dispatch case {k}"
                  for k in keys if k not in cases and k not in REWRITTEN]
    for k in keys:
        seen, cur = [], k
        while cur is not None:
            if cur in seen:
                route_bad.append(f"parent cycle at {k}")
                break
            if cur not in parent:
                route_bad.append(f"{k}: parent chain hits unknown {cur}")
                break
            seen.append(cur)
            cur = parent[cur]
        if parent[k] is None and k != "home":
            route_bad.append(f"{k}: null parent (dead end, only home may)")
    reachable = set(targets) | {"home"}
    reachable |= {k for k in keys if canon[k] in reachable}
    unreachable = sorted({canon[k] for k in keys} - reachable)
    print(f"reachable canonical routes: "
          f"{len(set(canon.values())) - len(unreachable)}/"
          f"{len(set(canon.values()))}; unreachable: {unreachable}")
    route_bad += [f"unreachable canonical route {u}" for u in unreachable]
    fail_list("route failures", route_bad, failures)

    # 3. manifest components denominator
    man = open(os.path.join(root, "android/app/src/main/AndroidManifest.xml"), encoding="utf-8").read()
    comps = sorted(set(re.findall(r'android:name="\.([A-Za-z0-9_]+)"', man)))
    comp_bad = []
    for c in comps:
        own = [f for f in java_files if os.path.basename(f) == c + ".java"]
        if not own:
            comp_bad.append(f"{c}: no class file")
            continue
        refs = sum(1 for f, s in corpus.items()
                   if f not in own and c in s)
        if refs == 0 and c not in SYSTEM_ENTRY:
            comp_bad.append(f"{c}: never referenced outside own file")
    print(f"manifest components: {len(comps)} {comps}")
    fail_list("manifest component failures", comp_bad, failures)

    # 4. string parity denominator
    sets = {}
    for d in ("values", "values-en", "values-de"):
        names = set()
        for f in glob.glob(os.path.join(
                root, f"android/app/src/main/res/{d}/strings*.xml")):
            for el in ET.parse(f).getroot():
                if el.tag in ("string", "plurals", "string-array") and el.get("name"):
                    if el.get("name") in names:
                        failures.append(f"{d}: duplicate string {el.get('name')}")
                    names.add(el.get("name"))
        sets[d] = names
        print(f"strings {d}: {len(names)}")
    parity_bad = []
    for d in ("values-en", "values-de"):
        parity_bad += [f"{d} missing {n}" for n in sorted(sets["values"] - sets[d])]
        parity_bad += [f"{d} extra {n}" for n in sorted(sets[d] - sets["values"])]
    fail_list("string parity failures", parity_bad, failures)

    # 5. suites denominator
    suite_bad = [f"js suite missing {s}" for s in reg.get("jsSuites", [])
                 if not os.path.isfile(os.path.join(root, s))]
    test_files = {os.path.basename(f)[:-5]: f for f in glob.glob(os.path.join(
        root, "android/app/src/test/java/**/*.java"), recursive=True)}
    for cls in reg.get("javaSuites", []):
        if cls not in test_files:
            suite_bad.append(f"java suite missing {cls}")
        elif "@Test" not in open(test_files[cls], encoding="utf-8").read() and \
                "@org.junit.Test" not in open(test_files[cls], encoding="utf-8").read():
            suite_bad.append(f"java suite {cls} has no @Test (undiscoverable)")
    print(f"js suites named: {len(reg.get('jsSuites', []))}; "
          f"java suites named: {len(reg.get('javaSuites', []))}; "
          f"java test files on disk: {len(test_files)}")
    fail_list("suite failures", suite_bad, failures)

    # 6. dual-source sync: specialist/vocabulary authoring sources are
    # merged into shipped packs with no builder, so an edit to either
    # source would silently not ship. Pin the merge here.
    sync_bad = []
    try:
        spec = json.load(open(os.path.join(
            root, "content/specialist-mini-tracks.json"), encoding="utf-8"))
        licence = json.load(open(os.path.join(
            root, "content/licence-pathway.json"), encoding="utf-8"))
        if spec.get("tracks") != licence.get("specialistTracks"):
            sync_bad.append("specialist tracks drift: content/"
                            "specialist-mini-tracks.json != licence-pathway "
                            "specialistTracks")
        if spec.get("artefacts") != licence.get("specialistArtefacts"):
            sync_bad.append("specialist artefacts drift: content/"
                            "specialist-mini-tracks.json != licence-pathway "
                            "specialistArtefacts")
        vocab = json.load(open(os.path.join(
            root, "content/vocabulary-extension.json"), encoding="utf-8"))
        glossary = {t["id"]: t for t in json.load(open(os.path.join(
            root, "content/glossary.json"), encoding="utf-8"))["terms"]}
        for term in vocab.get("terms", []):
            shipped = glossary.get(term["id"])
            if shipped is None:
                sync_bad.append(f"vocabulary term {term['id']} not in glossary")
                continue
            # glossary owns misconception/coverage enrichment; the source
            # owns identity + definition.
            for key in ("termDe", "termEn", "definition"):
                if term.get(key) != shipped.get(key):
                    sync_bad.append(f"vocabulary term {term['id']} {key} drift")
    except Exception as exc:  # fail closed, no content echoed
        sync_bad.append(f"dual-source sync unreadable ({type(exc).__name__})")
    print("dual-source sync: specialist tracks/artefacts + vocabulary terms")
    fail_list("dual-source sync failures", sync_bad, failures)

    print("WIREALL W6 GATE:", "FAIL" if failures else "PASS",
          f"({len(failures)} failures)")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "."))
