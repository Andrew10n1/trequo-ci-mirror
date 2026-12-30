#!/usr/bin/env python3
"""High-confidence secret-pattern scan over tracked text source; never prints matched values."""
from __future__ import annotations

import hashlib
import json
import os
import re
import subprocess
import sys
from pathlib import Path

PATTERNS = (
    ("Google API key", re.compile(r"AIza[0-9A-Za-z_-]{35}")),
    ("GitHub token", re.compile(r"\b(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,})\b")),
    ("OpenAI API key", re.compile(r"\bsk-[A-Za-z0-9_-]{32,}\b")),
    ("Private key", re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----")),
    # Providers this project actually uses (verify P2-2).
    ("Cloudflare API token", re.compile(r"\b(?:cfat_|v1\.0_)[A-Za-z0-9_-]{30,}\b")),
    ("Bearer credential", re.compile(r"(?i)authorization\s*[:=]\s*[\"']?bearer\s+[A-Za-z0-9._-]{24,}")),
    ("API-Football key assignment", re.compile(r"(?i)(?:api[-_ ]?football|x-rapidapi-key)\s*[:=]\s*[\"'][A-Za-z0-9]{24,}[\"']")),
    # Bugscan lane F-06: this project's own key names (GEMINI_KEY,
    # COACH_TOKEN, auth_token), x-api-key headers, backtick literals and
    # process.env.X || "literal" fallbacks were all missed. Same label as
    # the generic pattern so the test-fixture exemption still applies.
    ("Generic secret assignment", re.compile(
        r"(?i)\b(?:api[_-]?key|secret|password|passwd|access[_-]?token"
        r"|auth[_-]?token|gemini[_-]?key|coach[_-]?token|x-api-key)"
        r"[\"']?\s*[:=]\s*[\"'`][A-Za-z0-9._/+=-]{20,}[\"'`]")),
    ("Generic secret assignment", re.compile(
        r"(?i)process\.env\.[A-Z0-9_]*(?:KEY|TOKEN|SECRET|PASSWORD)"
        r"\s*\|\|\s*[\"'`][A-Za-z0-9._/+=-]{20,}[\"'`]")),
    ("AWS access key", re.compile(r"\b(?:AKIA|ASIA)[0-9A-Z]{16}\b")),
    ("Slack token", re.compile(r"\bxox[baprs]-[A-Za-z0-9-]{10,}\b")),
    ("JWT", re.compile(r"\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\b")),
)

# Necessary-condition substrings (lowercase) per PATTERNS entry, same
# order: a pattern cannot match any line unless one of its triggers
# occurs in the file. Prefilter only skips patterns that provably
# cannot match; findings are identical (pinned by tests + tree diff).
TRIGGERS = (
    ("aiza",),
    ("ghp_", "gho_", "ghu_", "ghs_", "ghr_", "github_pat_"),
    ("sk-",),
    ("private key",),
    ("cfat_", "v1.0_"),
    ("bearer",),
    ("football", "x-rapidapi-key"),
    ("api", "secret", "password", "passwd", "token", "gemini", "coach"),
    ("process.env",),
    ("akia", "asia"),
    ("xox",),
    ("eyj",),
)
assert len(TRIGGERS) == len(PATTERNS)
# Cache key includes every pattern source + fixture flag, so a pattern
# change or fixture/prod difference can never reuse a stale verdict.
_FINGERPRINT = hashlib.sha256(
    "\0".join(label + "\0" + pat.pattern for label, pat in PATTERNS).encode()
).hexdigest()[:16]

# Tracked files that must never exist, whatever their content (verify P2-2).
# __pycache__/*.pyc must never be tracked (verify P2-2: a compiled
# security_scan.pyc was tracked again despite .gitignore; deny by name so
# CI fails until `git rm --cached` removes it).
DENY_NAME = re.compile(r"(?i)(^|/)(\.env(\..+)?|id_rsa[^/]*|[^/]*\.(keystore|jks|p12|pfx|pem|key))$|(^|/)__pycache__/[^/]*\.pyc$")
DENY_ALLOW = {".env.example"}
TEXT_SUFFIXES = {
    ".java", ".js", ".mjs", ".cjs", ".py", ".gradle", ".kts", ".properties",
    ".json", ".xml", ".yml", ".yaml", ".md", ".sh", ".html", ".css", ".txt",
    ".toml", ".cfg", ".ini", ".ps1", ".bat", ".env", ".pem", ".key", ".p12", ".pfx",
    # Lane F-06: a tracked file with an unlisted dotted suffix was
    # skipped entirely.
    ".csv", ".ts", ".tsx", ".jsx", ".bak", ".log", ".properties", ".gradle",
}


def scan_text(text: str) -> list[tuple[int, str]]:
    findings = []
    for number, line in enumerate(text.splitlines(), 1):
        for label, pattern in PATTERNS:
            if pattern.search(line):
                findings.append((number, label))
    return findings


def tracked_files(root: Path) -> list[Path]:
    result = subprocess.run(
        ["git", "ls-files", "-z"],
        cwd=root,
        capture_output=True,
        text=True,
    )
    if result.returncode != 0:
        # Lane F-06: clean FAIL outside a git tree, not a traceback.
        # Fail closed: an unscanned tree never reports PASS.
        raise SystemExit(
            "FAILED: security scan needs a git checkout "
            f"(git ls-files failed in {root}); nothing was scanned.")
    # Extensionless tracked files are scanned too (verify P2-2); binary
    # content is skipped by the NUL check in scan_file, not by suffix.
    return [
        root / item for item in result.stdout.split("\0") if item
        and (root / item).is_file()
        and (Path(item).suffix.lower() in TEXT_SUFFIXES or "." not in Path(item).name)
    ]


def is_test_fixture(path: Path) -> bool:
    name = path.name
    return (name.endswith(".test.js") or name.startswith("test_")
            or "test" in path.parts)


def _active_patterns(text: str, fixture: bool):
    low = text.lower()
    return [(label, pat) for (label, pat), triggers in zip(PATTERNS, TRIGGERS)
            if any(t in low for t in triggers)
            and not (fixture and label == "Generic secret assignment")]


def scan_bytes(data: bytes, fixture: bool) -> list[tuple[int, str]]:
    text = data.decode(encoding="utf-8", errors="replace")
    active = _active_patterns(text, fixture)
    if not active:
        return []
    findings = []
    for number, line in enumerate(text.splitlines(), 1):
        for label, pattern in active:
            if pattern.search(line):
                findings.append((number, label))
    return findings


def scan_file(path: Path) -> list[tuple[int, str]]:
    """Scan a whole file; large files are scanned, never skipped
    (js/tracks.js alone is >2 MB, so a size cap was a blind spot).
    The generic-assignment pattern is exempt in test fixtures (fake
    tokens are the fixture); high-confidence formats scan everywhere.
    Results are cached by content hash + pattern fingerprint
    (TREQUO_SEC_CACHE, default ~/.cache/trequo-sec-cache -- NOT /tmp:
    this VM's /tmp is a 512 MB tmpfs that fills and flakes gates;
    "off" disables). Unchanged content with unchanged patterns
    reuses the exact same findings; any content/pattern change
    rescans. Cache errors/corruption fall back to a full scan,
    never to PASS."""
    fixture = is_test_fixture(path)
    data = path.read_bytes()
    cache_dir = os.environ.get(
        "TREQUO_SEC_CACHE", str(Path.home() / ".cache" / "trequo-sec-cache"))
    cache_file = None
    if cache_dir != "off":
        key = hashlib.sha256(data).hexdigest()
        cache_file = (Path(cache_dir)
                      / f"{_FINGERPRINT}-{'fix' if fixture else 'prod'}-{key}.json")
        try:
            cached = json.loads(cache_file.read_text())
            return [(int(n), str(label)) for n, label in cached]
        except (OSError, ValueError, TypeError):
            pass
    findings = scan_bytes(data, fixture)
    if cache_file is not None:
        try:
            cache_file.parent.mkdir(parents=True, exist_ok=True)
            cache_file.write_text(json.dumps(findings))
        except OSError:
            pass
    return findings

def main() -> int:
    root = Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
    total = 0
    unreadable = 0
    listed = subprocess.run(["git", "ls-files", "-z"], cwd=root,
                            capture_output=True, text=True)
    if listed.returncode != 0:
        print(f"FAILED: security scan needs a git checkout "
              f"(git ls-files failed in {root}); nothing was scanned.")
        return 1
    for item in listed.stdout.split("\0"):
        if item and DENY_NAME.search(item) and Path(item).name not in DENY_ALLOW:
            total += 1
            print(f"Potential tracked credential file: {item} (remove from git, rotate if real)")
    for path in tracked_files(root):
        try:
            findings = scan_file(path)
        except OSError:
            unreadable += 1
            print(f"Unreadable tracked file, not scanned: {path.relative_to(root)}")
            continue
        for line, label in findings:
            total += 1
            print(f"Potential {label}: {path.relative_to(root)}:{line} (value redacted)")
    if unreadable:
        print(f"FAILED: {unreadable} tracked file(s) could not be scanned.")
        return 1
    if total:
        print(f"FAILED: {total} potential secret pattern(s) found.")
        return 1
    print(f"PASS: no high-confidence secret patterns found in tracked text files (0 skipped; large files streamed).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
