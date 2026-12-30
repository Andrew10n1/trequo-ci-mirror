#!/usr/bin/env python3
"""Pixel comparison gate for Robolectric screenshots (needs Pillow only).

compare  BASELINE_DIR ACTUAL_DIR [--diff-dir D] [--pixel-tol N] [--max-diff-ratio R]
         [--unexpected fail|warn|ignore] [--json-out FILE]
    Exit 0 only if every baseline PNG has a matching, valid, same-size actual PNG whose
    differing-pixel ratio is <= R. A pixel differs when any RGBA channel differs by > N.
    Missing actual files, unreadable/invalid images, size mismatch and (with --unexpected fail)
    non-evidence actual files without a baseline all fail. Exit 1 = comparison failed,
    2 = usage/setup error.
    Report is grouped and deterministic (failing groups first, names sorted inside
    each group): missing / diff / invalid / unexpected fail; untracked-evidence
    (capture-/rd-/edit-/rp- renders, which have no pixel baseline and are gated
    by visual_evidence_gate.py instead) and untracked (warn mode) never fail.
    --json-out carries the same groups plus zero-filled summary counts.
approve  BASELINE_DIR ACTUAL_DIR NAME [NAME ...] [--note TEXT]
    Copies the named actual PNGs into the baseline dir and records sha256 + note in
    BASELINE_DIR/manifest.json. Refuses invalid, tiny or single-colour (blank) images.
    Run it only after a person has looked at the rendered screens.
"""
import argparse, hashlib, json, os, shutil, sys
from PIL import Image, ImageChops, UnidentifiedImageError

MIN_SIDE = 64
# Tightened 2026-12-25 (lane D): settled-head evidence compared 0px on
# all 4 baselines, so tol 8 / ratio 0.002 only hid real regressions --
# 0.002 of a 1233x2589 frame is ~6,400px, a whole dock label or icon.
# Tol 4 still absorbs single-step AA noise; ratio 0.0005 (~1,600px at
# that size, ~2,900px at hero 1644x3564) catches a vanished label.
# A red on an intended redesign is the gate working: inspect the diff
# image + contact sheet, then re-baseline via approve/promote. Never
# widen these to get green (AGENTS.md).
DEFAULT_PIXEL_TOL = 4
DEFAULT_MAX_RATIO = 0.0005

# Evidence renders: produced every shotsTest run, pinned by name/size/dock-ink
# in visual_evidence_gate.py, but carrying no pixel baseline. Reporting them
# in the same UNTRACKED bucket as a stray render buried the real cd-* diffs
# (Semaphore 6ec800da: dozens of capture-/rd-/edit- lines around 4 DIFFs),
# so they are their own non-failing group in every --unexpected mode except
# ignore (which omits untracked files entirely, as asked). A baselined
# evidence file (promote_visual_baselines.py) still compares normally: only
# files WITHOUT a baseline land here.
EVIDENCE_PREFIXES = ('capture-', 'rd-', 'edit-', 'rp-')

# Fixed group order for text + JSON: failures first (missing before diff, so
# a wiped shots dir reads as missing, not as a redesign), then non-failing
# untracked groups, then ok. Names sort inside each group, so two runs over
# the same dirs produce byte-identical reports.
GROUP_ORDER = ('missing', 'diff', 'invalid', 'unexpected',
               'untracked', 'untracked-evidence', 'ok')
_STATUS_CATEGORY = {
    'MISSING': 'missing',
    'DIFF': 'diff', 'SIZE': 'diff',
    'INVALID': 'invalid', 'BAD_BASELINE': 'invalid',
    'UNEXPECTED': 'unexpected',
    'UNTRACKED': 'untracked',
    'UNTRACKED-EVIDENCE': 'untracked-evidence',
    'OK': 'ok',
}
_FAILING_CATEGORIES = frozenset(('missing', 'diff', 'invalid', 'unexpected'))


def is_evidence(name):
    return name.startswith(EVIDENCE_PREFIXES)


def _entry(name, status, detail, **extra):
    category = _STATUS_CATEGORY[status]
    entry = dict(name=name, status=status, category=category,
                 failing=category in _FAILING_CATEGORIES, detail=detail)
    entry.update(extra)
    return entry


def sort_report(report):
    return sorted(report,
                  key=lambda r: (GROUP_ORDER.index(r['category']), r['name']))


def summarize(report, manifest_errors=()):
    """Zero-filled counts per group + failing/non-failing totals (JSON-safe)."""
    summary = {group: 0 for group in GROUP_ORDER}
    for r in report:
        summary[r['category']] += 1
    summary['failing'] = sum(1 for r in report if r['failing'])
    summary['non_failing'] = len(report) - summary['failing']
    summary['manifest_errors'] = len(manifest_errors)
    summary['total'] = len(report)
    return summary


def grouped_names(report):
    """{category: [names sorted]} for every group, empty groups included."""
    groups = {group: [] for group in GROUP_ORDER}
    for r in sort_report(report):
        groups[r['category']].append(r['name'])
    return groups


_GROUP_HEADINGS = {
    'missing': 'FAIL missing (baseline render not produced)',
    'diff': 'FAIL diff (pixel/size change vs baseline; inspect, then rebaseline only after inspection)',
    'invalid': 'FAIL invalid (unreadable baseline or actual)',
    'unexpected': 'FAIL unexpected (no baseline, --unexpected fail)',
    'untracked': 'NON-FAILING untracked (no baseline, warn only)',
    'untracked-evidence': 'NON-FAILING untracked-evidence '
                          '(capture-/rd-/edit-/rp- evidence renders, no pixel '
                          'baseline; gated by visual_evidence_gate.py)',
    'ok': 'PASS ok',
}


def format_report(report, manifest_errors=()):
    """Grouped, stable text report lines (no trailing RESULT line)."""
    lines = []
    if manifest_errors:
        lines.append('FAIL manifest (%d):' % len(manifest_errors))
        lines += ['  MANIFEST %s' % e for e in sorted(manifest_errors)]
    by_group = {group: [] for group in GROUP_ORDER}
    for r in sort_report(report):
        by_group[r['category']].append(r)
    for group in GROUP_ORDER:
        entries = by_group[group]
        if not entries:
            continue
        lines.append('%s (%d):' % (_GROUP_HEADINGS[group], len(entries)))
        lines += ['  %-18s %s  %s' % (r['status'], r['name'], r['detail'])
                  for r in entries]
    s = summarize(report, manifest_errors)
    lines.append(
        'SUMMARY missing=%(missing)d diff=%(diff)d invalid=%(invalid)d '
        'unexpected=%(unexpected)d untracked=%(untracked)d '
        'untracked-evidence=%(untracked-evidence)d ok=%(ok)d '
        'manifest_errors=%(manifest_errors)d total=%(total)d' % s)
    return lines


class ImageProblem(Exception):
    pass


def check_thresholds(pixel_tol, max_ratio):
    """Reject values that would silently disable or always trip the gate."""
    if isinstance(pixel_tol, bool) or not isinstance(pixel_tol, int) or not 0 <= pixel_tol <= 64:
        raise ValueError('pixel tolerance must be an integer 0..64, got %r' % (pixel_tol,))
    if isinstance(max_ratio, bool) or not isinstance(max_ratio, (int, float)) \
            or max_ratio != max_ratio or not 0 <= max_ratio <= 0.05:
        raise ValueError('max diff ratio must be a finite number 0..0.05, got %r' % (max_ratio,))


def load(path):
    try:
        with Image.open(path) as im:
            im.load()
            if im.format != 'PNG':
                raise ImageProblem('not a PNG (%s)' % im.format)
            return im.convert('RGBA')
    except ImageProblem:
        raise
    except (UnidentifiedImageError, OSError, SyntaxError, ValueError) as e:
        raise ImageProblem('invalid image: %s' % e)


def is_blank(im):
    return im.getextrema() is not None and len(im.convert('RGBA').getcolors(1) or []) == 1


def compare_images(base, act, pixel_tol=DEFAULT_PIXEL_TOL, max_ratio=DEFAULT_MAX_RATIO):
    """Return dict(ok, reason, diff_pixels, total, ratio, diff_image)."""
    check_thresholds(pixel_tol, max_ratio)
    if base.size != act.size:
        return dict(ok=False, reason='size mismatch: baseline %dx%d vs actual %dx%d' % (base.size + act.size),
                    diff_pixels=None, total=None, ratio=None, diff_image=None)
    d = ImageChops.difference(base, act)
    chans = d.split()
    worst = chans[0]
    for c in chans[1:]:
        worst = ImageChops.lighter(worst, c)
    mask = worst.point(lambda v: 255 if v > pixel_tol else 0)
    hist = mask.histogram()
    diff = hist[255]
    total = base.size[0] * base.size[1]
    ratio = diff / total
    ok = ratio <= max_ratio
    out = None
    if diff:
        out = Image.merge('RGBA', (mask, Image.new('L', base.size, 0), Image.new('L', base.size, 0), mask.point(lambda v: 255 if v else 0)))
        faded = Image.blend(act.convert('RGB'), Image.new('RGB', base.size, (0, 0, 0)), 0.6).convert('RGBA')
        out = Image.alpha_composite(faded, out)
    return dict(ok=ok, reason=None if ok else 'diff ratio %.5f > %.5f (%d of %d px)' % (ratio, max_ratio, diff, total),
                diff_pixels=diff, total=total, ratio=ratio, diff_image=out)


def pngs(d):
    return sorted(f for f in os.listdir(d) if f.lower().endswith('.png')) if os.path.isdir(d) else []


def compare_dirs(base_dir, act_dir, diff_dir=None, pixel_tol=DEFAULT_PIXEL_TOL,
                 max_ratio=DEFAULT_MAX_RATIO, unexpected='warn'):
    """Return (ok, report list of dict(name,status,detail))."""
    check_thresholds(pixel_tol, max_ratio)
    if not os.path.isdir(base_dir):
        raise FileNotFoundError('baseline dir not found: %s' % base_dir)
    if not os.path.isdir(act_dir):
        raise FileNotFoundError('actual dir not found: %s' % act_dir)
    base, act = pngs(base_dir), pngs(act_dir)
    if not base:
        raise FileNotFoundError('baseline dir has no PNG files: %s' % base_dir)
    report = []
    for n in base:
        if n not in act:
            report.append(_entry(n, 'MISSING', 'no actual render'))
            continue
        try:
            b = load(os.path.join(base_dir, n))
        except ImageProblem as e:
            report.append(_entry(n, 'BAD_BASELINE', str(e)))
            continue
        try:
            a = load(os.path.join(act_dir, n))
        except ImageProblem as e:
            report.append(_entry(n, 'INVALID', str(e)))
            continue
        r = compare_images(b, a, pixel_tol, max_ratio)
        if diff_dir and r['diff_image'] is not None:
            # Also on a passing-but-nonzero diff: near-threshold drift
            # must be inspectable before it becomes a failure.
            os.makedirs(diff_dir, exist_ok=True)
            r['diff_image'].save(os.path.join(diff_dir, 'diff-' + n))
        if r['ok']:
            report.append(_entry(n, 'OK', '%d px differ (ratio %.6f)' % (r['diff_pixels'], r['ratio']), diff_pixels=r['diff_pixels'], ratio=r['ratio']))
        else:
            report.append(_entry(n, 'DIFF' if r['diff_pixels'] is not None else 'SIZE', r['reason'], diff_pixels=r['diff_pixels'], ratio=r['ratio']))
    for n in act:
        if n not in base and unexpected != 'ignore':
            if is_evidence(n):
                # Never failing, even under --unexpected fail: these renders
                # are required/pinned by visual_evidence_gate.py; failing
                # them here for lacking a pixel baseline would make the
                # gate unpassable without baselining ~130 evidence PNGs.
                report.append(_entry(n, 'UNTRACKED-EVIDENCE',
                                     'evidence render, no pixel baseline '
                                     '(non-failing)'))
            elif unexpected == 'fail':
                report.append(_entry(n, 'UNEXPECTED', 'no baseline'))
            else:
                report.append(_entry(n, 'UNTRACKED', 'no baseline (warn only)'))
    report = sort_report(report)
    return not any(r['failing'] for r in report), report


def sha256(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        h.update(f.read())
    return h.hexdigest()


def approve(base_dir, act_dir, names, note='', metadata=None):
    """Copy inspected actual renders into baselines. Raises ImageProblem on unusable images.

    metadata: optional JSON-serialisable dict merged into every manifest
    entry (rebaseline_visual.py records candidate SHA / inspector / date /
    contact-sheet hash there). It may not override sha256/note, which this
    function owns. All names are validated before any file is copied."""
    metadata = dict(metadata or {})
    if set(metadata) & {'sha256', 'note'}:
        raise ImageProblem('metadata may not override sha256/note')
    try:
        json.dumps(metadata)
    except (TypeError, ValueError) as e:
        raise ImageProblem('metadata is not JSON-serialisable: %s' % e)
    os.makedirs(base_dir, exist_ok=True)
    mpath = os.path.join(base_dir, 'manifest.json')
    man = json.load(open(mpath)) if os.path.exists(mpath) else {}
    for n in names:
        if os.path.basename(n) != n or not n.lower().endswith('.png'):
            raise ImageProblem('%s: name must be a plain .png file name' % n)
        src = os.path.join(act_dir, n)
        if not os.path.isfile(src):
            raise ImageProblem('%s: not found in %s' % (n, act_dir))
        im = load(src)
        if min(im.size) < MIN_SIDE:
            raise ImageProblem('%s: too small (%dx%d)' % ((n,) + im.size))
        if is_blank(im):
            raise ImageProblem('%s: image is a single colour (blank), refusing to baseline' % n)
    for n in names:
        shutil.copyfile(os.path.join(act_dir, n), os.path.join(base_dir, n))
        man[n] = dict(sha256=sha256(os.path.join(base_dir, n)), note=note,
                      **metadata)
    with open(mpath, 'w') as f:
        json.dump(man, f, indent=2, sort_keys=True)
        f.write('\n')


def verify_manifest(base_dir):
    """Baselines must match manifest hashes and every baseline must be listed (no unapproved files)."""
    mpath = os.path.join(base_dir, 'manifest.json')
    if not os.path.exists(mpath):
        return ['manifest.json missing']
    try:
        man = json.load(open(mpath))
    except (OSError, ValueError) as e:
        return ['manifest.json unreadable: %s' % e]
    if not isinstance(man, dict):
        return ['manifest.json is not an object']
    errs = []
    for n in pngs(base_dir):
        entry = man.get(n)
        if entry is None:
            errs.append('%s: baseline not in manifest (unapproved)' % n)
        elif not isinstance(entry, dict) or not entry.get('sha256'):
            errs.append('%s: manifest entry has no sha256' % n)
        elif entry['sha256'] != sha256(os.path.join(base_dir, n)):
            errs.append('%s: hash differs from manifest' % n)
    for n in sorted(man):
        if not os.path.exists(os.path.join(base_dir, n)):
            errs.append('%s: in manifest but file missing' % n)
    return sorted(errs)


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = p.add_subparsers(dest='cmd', required=True)
    c = sub.add_parser('compare')
    c.add_argument('baseline'); c.add_argument('actual')
    c.add_argument('--diff-dir')
    c.add_argument('--pixel-tol', type=int, default=DEFAULT_PIXEL_TOL)
    c.add_argument('--max-diff-ratio', type=float, default=DEFAULT_MAX_RATIO)
    c.add_argument('--unexpected', choices=['fail', 'warn', 'ignore'], default='warn')
    c.add_argument('--json-out', help='write machine-readable compare report')
    a = sub.add_parser('approve')
    a.add_argument('baseline'); a.add_argument('actual'); a.add_argument('names', nargs='+')
    a.add_argument('--note', default='')
    args = p.parse_args(argv)
    try:
        if args.cmd == 'compare':
            errs = verify_manifest(args.baseline) if os.path.isdir(args.baseline) else []
            ok, rep = compare_dirs(args.baseline, args.actual, args.diff_dir, args.pixel_tol,
                                   args.max_diff_ratio, args.unexpected)
            for line in format_report(rep, errs):
                print(line)
            ok = ok and not errs
            if args.json_out:
                parent = os.path.dirname(os.path.abspath(args.json_out))
                os.makedirs(parent, exist_ok=True)
                with open(args.json_out, 'w') as f:
                    json.dump(dict(ok=ok, pixel_tol=args.pixel_tol,
                                   max_diff_ratio=args.max_diff_ratio,
                                   evidence_prefixes=list(EVIDENCE_PREFIXES),
                                   summary=summarize(rep, errs),
                                   groups=grouped_names(rep),
                                   manifest_errors=sorted(errs), report=rep),
                              f, indent=2, sort_keys=True)
                    f.write('\n')
            print('RESULT:', 'PASS' if ok else 'FAIL')
            return 0 if ok else 1
        approve(args.baseline, args.actual, args.names, args.note)
        print('approved:', ' '.join(args.names))
        return 0
    except (FileNotFoundError, ImageProblem, ValueError) as e:
        print('ERROR:', e, file=sys.stderr)
        return 2


if __name__ == '__main__':
    sys.exit(main())
