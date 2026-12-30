#!/usr/bin/env python3
"""D-11 zero-caller gate (fix101; hardened bugscan lane F-09). Scans
android main sources for top-level types with no reference from any other
main source file. Test-only references do not count as alive. Known dead
classes live in tools/dead-code-allowlist.txt with a reason per line; the
gate fails on NEW zero-caller classes and on allowlist entries that became
alive or vanished (stale allowlist). It never deletes anything: deletion
is a human/integrator step after this gate confirms zero callers on the
full tree (integration lesson: never delete on name scans alone —
reflection, manifests and resources must be checked by the deleter).

Lane F-09 fixes: classes are keyed by fully-qualified name (package +
simple name), so a dead twin of a live same-named class in another
package is no longer invisible; comments and string literals are stripped
before tokenising, so `// TODO: use Foo` no longer keeps Foo alive; a
reference counts only from the same package, via an import of the FQCN,
or via the FQCN written out. Allowlist lines may name the FQCN or (legacy)
the simple name; a simple-name entry covers every dead twin with that
name and is stale only when none of them is dead.
Usage: python3 tools/dead-code-gate.py [repo_root]"""
import os, re, sys
ROOT = sys.argv[1] if len(sys.argv) > 1 else os.getcwd()
MAIN = os.path.join(ROOT, "android/app/src/main/java")
ALLOW = os.path.join(ROOT, "tools/dead-code-allowlist.txt")
files = {}
for dirpath, _, names in os.walk(MAIN):
    for n in names:
        if n.endswith(".java"):
            p = os.path.join(dirpath, n)
            files[p] = open(p, encoding="utf-8", errors="replace").read()


def strip_comments_strings(text):
    """Blank out comments and string/char literals (state machine, so a
    // inside a string does not truncate the line and a quote inside a
    comment does not start a string). Newlines are preserved."""
    out, i, n = [], 0, len(text)
    while i < n:
        c = text[i]
        two = text[i:i + 2]
        if two == "//":
            j = text.find("\n", i)
            j = n if j < 0 else j
            out.append(" " * (j - i)); i = j
        elif two == "/*":
            j = text.find("*/", i + 2)
            j = n if j < 0 else j + 2
            out.append("".join("\n" if ch == "\n" else " "
                               for ch in text[i:j])); i = j
        elif c in "\"'":
            j = i + 1
            while j < n and text[j] != c:
                j += 2 if text[j] == "\\" else 1
            j = min(j + 1, n)
            out.append(" " * (j - i)); i = j
        else:
            out.append(c); i += 1
    return "".join(out)


code = {p: strip_comments_strings(t) for p, t in files.items()}
package = {}
for p, text in code.items():
    m = re.search(r"^\s*package\s+([\w.]+)\s*;", text, re.M)
    package[p] = m.group(1) if m else ""
classes = {}  # FQCN -> defining file
for p, text in code.items():
    for m in re.finditer(r"^(?:public\s+|final\s+|abstract\s+)*"
                         r"(?:class|interface|enum|record|@interface)\s+(\w+)",
                         text, re.M):
        fqcn = f"{package[p]}.{m.group(1)}" if package[p] else m.group(1)
        classes.setdefault(fqcn, p)
allow = {}
if os.path.exists(ALLOW):
    for line in open(ALLOW, encoding="utf-8"):
        line = line.strip()
        if line and not line.startswith("#"):
            name, _, reason = line.partition(" ")
            allow[name] = reason.strip()
# Reference evidence per file: identifier tokens, imports, FQCN mentions.
tokens = {p: set(re.findall(r"[A-Za-z_]\w*", text)) for p, text in code.items()}
imports = {p: set(re.findall(r"^\s*import\s+(?:static\s+)?([\w.*]+)",
                             text, re.M)) for p, text in code.items()}
def _dotted(text):
    # Every dotted name plus its prefixes: a use of
    # com.pitchcraft.coach.upgrade.Foo.CONST references Foo.
    out = set()
    for name in re.findall(r"[A-Za-z_]\w*(?:\.[A-Za-z_]\w*)+", text):
        parts = name.split(".")
        for i in range(2, len(parts) + 1):
            out.add(".".join(parts[:i]))
    return out


dotted = {p: _dotted(text) for p, text in code.items()}


def referenced(fqcn, own):
    simple = fqcn.rsplit(".", 1)[-1]
    pkg = fqcn.rsplit(".", 1)[0] if "." in fqcn else ""
    for p in files:
        if p == own:
            continue
        if fqcn in imports[p] or fqcn in dotted[p]:
            return True
        # Same-package simple-name use; a token in another package with
        # no import cannot legally name this class.
        if package[p] == pkg and simple in tokens[p]:
            return True
        # Wildcard import of the defining package.
        if pkg and f"{pkg}.*" in imports[p] and simple in tokens[p]:
            return True
    return False


dead = [fqcn for fqcn, own in sorted(classes.items())
        if not referenced(fqcn, own)]
dead_simple = {d.rsplit(".", 1)[-1] for d in dead}
problems = []
for fqcn in dead:
    simple = fqcn.rsplit(".", 1)[-1]
    entry = fqcn if fqcn in allow else simple if simple in allow else None
    if entry is None:
        problems.append(f"NEW zero-caller class: {fqcn} ({classes[fqcn]})")
    elif not allow[entry]:
        problems.append(f"allowlist entry without reason: {entry}")
for name in allow:
    if "." in name:
        if name not in classes:
            problems.append(f"stale allowlist (class gone, remove line): {name}")
        elif name not in dead:
            problems.append(f"stale allowlist (class now has callers): {name}")
    elif name not in dead_simple:
        problems.append(f"stale allowlist (no dead class named {name})")
print(f"main classes={len(classes)} zero-caller={len(dead)} allowlisted={len(allow)}")
for fqcn in dead:
    simple = fqcn.rsplit(".", 1)[-1]
    print("dead:", fqcn, "-",
          allow.get(fqcn, allow.get(simple, "NOT ALLOWLISTED")))
if problems:
    print("\n".join(problems)); sys.exit(1)
print("dead-code gate OK")
