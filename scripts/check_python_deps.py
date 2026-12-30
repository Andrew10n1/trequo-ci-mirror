#!/usr/bin/env python3
"""Check that third-party imports under scripts/ are declared in requirements.txt.

Standard library only, so it can run before anything is installed:
    python3 -I scripts/check_python_deps.py [--root <repo-root>]

Exit 0: every third-party import in scripts/**/*.py maps to a pinned
distribution in scripts/requirements.txt, and every pinned distribution is
used. Exit 1: prints one line per problem. This checks declaration, not
installation; it never installs or imports the packages.
"""
import argparse
import ast
import re
import sys
from pathlib import Path

# Import name -> distribution name, for the packages scripts/ is allowed to use.
# A new third-party import must be added here AND pinned in requirements.txt
# in the same change; an unmapped import is a failure, not a silent pass.
IMPORT_TO_DIST = {
    "PIL": "pillow",
    "numpy": "numpy",
    "pandas": "pandas",
}


def third_party_imports(path):
    """Top-level imported module names in one file that are not stdlib/local."""
    tree = ast.parse(path.read_text(encoding="utf-8"), filename=str(path))
    names = set()
    for node in ast.walk(tree):
        if isinstance(node, ast.Import):
            names.update(alias.name.split(".")[0] for alias in node.names)
        elif isinstance(node, ast.ImportFrom) and node.level == 0 and node.module:
            names.add(node.module.split(".")[0])
    stdlib = getattr(sys, "stdlib_module_names", set())
    return {n for n in names if n not in stdlib}


def pinned_distributions(requirements):
    """Distribution names pinned with == in a requirements file."""
    pinned, unpinned = set(), []
    for raw in requirements.read_text(encoding="utf-8").splitlines():
        line = raw.split("#", 1)[0].strip()
        if not line:
            continue
        match = re.match(r"^([A-Za-z0-9_.-]+)(\[[^\]]*\])?\s*==\s*\S+$", line)
        if match:
            pinned.add(match.group(1).lower().replace("_", "-"))
        else:
            unpinned.append(line)
    return pinned, unpinned


def check(root):
    scripts = root / "scripts"
    requirements = scripts / "requirements.txt"
    problems = []
    if not requirements.is_file():
        return ["scripts/requirements.txt is missing"]
    pinned, unpinned = pinned_distributions(requirements)
    for line in unpinned:
        problems.append(f"requirements.txt: not pinned with ==: {line!r}")

    local_modules = {p.stem for p in scripts.rglob("*.py")}
    used_dists = set()
    for path in sorted(scripts.rglob("*.py")):
        for name in sorted(third_party_imports(path) - local_modules):
            dist = IMPORT_TO_DIST.get(name)
            if dist is None:
                problems.append(
                    f"{path.relative_to(root)}: undeclared third-party import "
                    f"{name!r} (add it to IMPORT_TO_DIST and pin it, or remove it)"
                )
            elif dist not in pinned:
                problems.append(
                    f"{path.relative_to(root)}: import {name!r} needs pinned "
                    f"distribution {dist!r} in scripts/requirements.txt"
                )
            else:
                used_dists.add(dist)
    for dist in sorted(pinned - used_dists):
        problems.append(f"requirements.txt: pinned {dist!r} is not imported under scripts/")
    return problems


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", default=str(Path(__file__).resolve().parent.parent),
                        help="repository root (default: parent of scripts/)")
    args = parser.parse_args(argv)
    problems = check(Path(args.root))
    for problem in problems:
        print(problem)
    if problems:
        print(f"python deps check FAILED ({len(problems)} problem(s))")
        return 1
    print("python deps check OK: scripts/ imports match pinned requirements.txt")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
